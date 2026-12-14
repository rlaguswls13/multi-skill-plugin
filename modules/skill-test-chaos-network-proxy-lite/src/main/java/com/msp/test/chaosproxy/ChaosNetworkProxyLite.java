package com.msp.test.chaosproxy;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Lightweight loopback TCP chaos proxy (bound to ephemeral port {@code 0}) supporting
 * runtime latency injection and connection blackhole/reset simulation for resilience tests.
 */
public final class ChaosNetworkProxyLite implements AutoCloseable {

    private final ServerSocket serverSocket;
    private final String upstreamHost;
    private final int upstreamPort;
    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();
    private final AtomicBoolean running = new AtomicBoolean(true);
    private final AtomicLong latencyMillis = new AtomicLong(0);
    private final AtomicBoolean dropConnections = new AtomicBoolean(false);
    private final AtomicLong proxiedConnections = new AtomicLong(0);

    public ChaosNetworkProxyLite(String upstreamHost, int upstreamPort) throws IOException {
        this.upstreamHost = upstreamHost;
        this.upstreamPort = upstreamPort;
        this.serverSocket = new ServerSocket(0, 50, InetAddress.getLoopbackAddress());
        executor.submit(this::acceptLoop);
    }

    public int listenPort() { return serverSocket.getLocalPort(); }
    public void setLatencyMillis(long millis) { latencyMillis.set(Math.max(0L, millis)); }
    public void setDropConnections(boolean drop) { dropConnections.set(drop); }
    public long proxiedConnections() { return proxiedConnections.get(); }

    private void acceptLoop() {
        while (running.get()) {
            try {
                Socket client = serverSocket.accept();
                executor.submit(() -> handleClient(client));
            } catch (IOException ignored) {
                if (!running.get()) break;
            }
        }
    }

    private void handleClient(Socket client) {
        proxiedConnections.incrementAndGet();
        try (client) {
            if (dropConnections.get()) return;
            long delay = latencyMillis.get();
            if (delay > 0) Thread.sleep(delay);
            try (Socket upstream = new Socket(upstreamHost, upstreamPort)) {
                var f1 = executor.submit(() -> pump(client.getInputStream(), upstream.getOutputStream()));
                var f2 = executor.submit(() -> pump(upstream.getInputStream(), client.getOutputStream()));
                f1.get();
                upstream.shutdownOutput();
                f2.get();
            }
        } catch (Exception ignored) {
            // Connection closed/reset
        }
    }

    private static Void pump(InputStream in, OutputStream out) {
        byte[] buf = new byte[4096];
        try {
            int n;
            while ((n = in.read(buf)) != -1) {
                out.write(buf, 0, n);
                out.flush();
            }
        } catch (IOException ignored) {}
        return null;
    }

    @Override
    public void close() throws IOException {
        running.set(false);
        serverSocket.close();
        executor.shutdownNow();
    }
}

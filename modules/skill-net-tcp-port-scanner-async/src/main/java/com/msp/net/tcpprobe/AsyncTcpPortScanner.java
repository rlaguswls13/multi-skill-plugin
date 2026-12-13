package com.msp.net.tcpprobe;

import java.io.IOException;
import java.net.ConnectException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.TreeSet;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.Semaphore;

/**
 * Pure Java 21 Virtual Thread based asynchronous TCP port reachability prober.
 *
 * <p>Uses {@link Executors#newVirtualThreadPerTaskExecutor()} with bounded semaphore concurrency
 * so large port scans stay responsive without exhausting OS file descriptors.</p>
 */
public final class AsyncTcpPortScanner {

    public static final int DEFAULT_MAX_CONCURRENCY = 256;
    public static final int MIN_PORT = 1;
    public static final int MAX_PORT = 65535;

    private AsyncTcpPortScanner() {
    }

    /**
     * Probes a single TCP port on the given host.
     */
    public static PortProbeResult probe(String host, int port, Duration timeout) {
        String normalizedHost = validateHost(host);
        validatePort(port);
        int timeoutMs = validateTimeoutMillis(timeout);

        long startNanos = System.nanoTime();
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(normalizedHost, port), timeoutMs);
            long elapsedMs = (System.nanoTime() - startNanos) / 1_000_000L;
            return new PortProbeResult(normalizedHost, port, PortStatus.OPEN, elapsedMs, null);
        } catch (SocketTimeoutException e) {
            long elapsedMs = (System.nanoTime() - startNanos) / 1_000_000L;
            return new PortProbeResult(normalizedHost, port, PortStatus.TIMEOUT, elapsedMs, e.getMessage());
        } catch (ConnectException e) {
            long elapsedMs = (System.nanoTime() - startNanos) / 1_000_000L;
            return new PortProbeResult(normalizedHost, port, PortStatus.CLOSED, elapsedMs, e.getMessage());
        } catch (IOException e) {
            long elapsedMs = (System.nanoTime() - startNanos) / 1_000_000L;
            return new PortProbeResult(normalizedHost, port, PortStatus.ERROR, elapsedMs, e.getMessage());
        }
    }

    /**
     * Concurrently scans a collection of TCP ports using Java 21 virtual threads
     * with {@link #DEFAULT_MAX_CONCURRENCY}.
     */
    public static TcpPortScanReport scan(String host, Collection<Integer> ports, Duration connectTimeout) {
        return scan(host, ports, connectTimeout, DEFAULT_MAX_CONCURRENCY);
    }

    /**
     * Concurrently scans a collection of TCP ports using Java 21 virtual threads
     * with bounded concurrency. Duplicate ports are deduplicated and results are
     * returned in ascending port order.
     */
    public static TcpPortScanReport scan(
            String host,
            Collection<Integer> ports,
            Duration connectTimeout,
            int maxConcurrency
    ) {
        String normalizedHost = validateHost(host);
        Objects.requireNonNull(ports, "ports must not be null");
        validateTimeoutMillis(connectTimeout);
        if (maxConcurrency < 1) {
            throw new IllegalArgumentException("maxConcurrency must be >= 1: " + maxConcurrency);
        }

        TreeSet<Integer> sortedPorts = new TreeSet<>();
        for (Integer port : ports) {
            if (port == null) {
                throw new IllegalArgumentException("ports must not contain null elements");
            }
            validatePort(port);
            sortedPorts.add(port);
        }

        if (sortedPorts.isEmpty()) {
            return new TcpPortScanReport(normalizedHost, List.of(), 0L);
        }

        long scanStartNanos = System.nanoTime();
        Semaphore limiter = new Semaphore(maxConcurrency);
        List<Future<PortProbeResult>> futures = new ArrayList<>(sortedPorts.size());

        try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
            for (int port : sortedPorts) {
                futures.add(executor.submit(() -> {
                    limiter.acquire();
                    try {
                        return probe(normalizedHost, port, connectTimeout);
                    } finally {
                        limiter.release();
                    }
                }));
            }

            List<PortProbeResult> results = new ArrayList<>(sortedPorts.size());
            for (Future<PortProbeResult> future : futures) {
                results.add(future.get());
            }
            long totalMs = (System.nanoTime() - scanStartNanos) / 1_000_000L;
            return new TcpPortScanReport(normalizedHost, results, totalMs);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("TCP port scan interrupted", e);
        } catch (Exception e) {
            throw new IllegalStateException("TCP port scan failed: " + e.getMessage(), e);
        }
    }

    /**
     * Scans an inclusive range of ports {@code [startPort..endPort]}.
     */
    public static TcpPortScanReport scanRange(
            String host,
            int startPort,
            int endPort,
            Duration connectTimeout,
            int maxConcurrency
    ) {
        validatePort(startPort);
        validatePort(endPort);
        if (startPort > endPort) {
            throw new IllegalArgumentException("startPort (" + startPort + ") must be <= endPort (" + endPort + ")");
        }
        List<Integer> ports = new ArrayList<>(endPort - startPort + 1);
        for (int p = startPort; p <= endPort; p++) {
            ports.add(p);
        }
        return scan(host, ports, connectTimeout, maxConcurrency);
    }

    /**
     * Executes a port scan asynchronously on a virtual thread and returns a {@link CompletableFuture}.
     */
    public static CompletableFuture<TcpPortScanReport> scanAsync(
            String host,
            Collection<Integer> ports,
            Duration connectTimeout,
            int maxConcurrency
    ) {
        String normalizedHost = validateHost(host);
        Objects.requireNonNull(ports, "ports must not be null");
        validateTimeoutMillis(connectTimeout);
        if (maxConcurrency < 1) {
            throw new IllegalArgumentException("maxConcurrency must be >= 1: " + maxConcurrency);
        }
        List<Integer> portCopy = List.copyOf(ports);
        return CompletableFuture.supplyAsync(
                () -> scan(normalizedHost, portCopy, connectTimeout, maxConcurrency),
                runnable -> Thread.ofVirtual().name("tcp-port-scan-coordinator").start(runnable)
        );
    }

    private static String validateHost(String host) {
        if (host == null || host.isBlank()) {
            throw new IllegalArgumentException("host must not be null or blank");
        }
        return host.trim();
    }

    private static void validatePort(int port) {
        if (port < MIN_PORT || port > MAX_PORT) {
            throw new IllegalArgumentException("port must be between 1 and 65535: " + port);
        }
    }

    private static int validateTimeoutMillis(Duration timeout) {
        Objects.requireNonNull(timeout, "timeout must not be null");
        long millis = timeout.toMillis();
        if (millis <= 0 || millis > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("timeout must be positive and <= Integer.MAX_VALUE ms: " + timeout);
        }
        return (int) millis;
    }
}

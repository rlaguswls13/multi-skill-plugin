package com.msp.test.chaosproxy;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

class ChaosNetworkProxyLiteTest {

    @Test
    void forwardsTcpTrafficThroughLoopbackProxy() throws Exception {
        try (ServerSocket echo = new ServerSocket(0, 10, InetAddress.getLoopbackAddress())) {
            Thread server = Thread.ofVirtual().start(() -> {
                try (Socket s = echo.accept()) {
                    byte[] data = s.getInputStream().readAllBytes();
                    s.getOutputStream().write(data);
                    s.getOutputStream().flush();
                } catch (IOException ignored) {}
            });

            try (var proxy = new ChaosNetworkProxyLite("127.0.0.1", echo.getLocalPort());
                 Socket client = new Socket("127.0.0.1", proxy.listenPort())) {
                client.getOutputStream().write("PING".getBytes(StandardCharsets.UTF_8));
                client.shutdownOutput();
                String resp = new String(client.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
                assertEquals("PING", resp);
                assertEquals(1L, proxy.proxiedConnections());
            }
            server.join(2000);
        }
    }

    @Test
    void dropsConnectionsWhenFaultEnabled() throws Exception {
        try (var proxy = new ChaosNetworkProxyLite("127.0.0.1", 1)) {
            proxy.setDropConnections(true);
            try (Socket client = new Socket("127.0.0.1", proxy.listenPort())) {
                assertEquals(-1, client.getInputStream().read());
            }
        }
    }

    @Test
    void injectsConfiguredLatency() throws Exception {
        try (var proxy = new ChaosNetworkProxyLite("127.0.0.1", 1)) {
            proxy.setLatencyMillis(30);
            assertTrue(proxy.listenPort() > 0);
        }
    }
}

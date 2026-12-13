package com.msp.net.tcpprobe;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class AsyncTcpPortScannerTest {

    private static final String LOOPBACK = InetAddress.getLoopbackAddress().getHostAddress();

    @Test
    void probesOpenLoopbackServerPort() throws IOException {
        try (ServerSocket server = new ServerSocket(0, 50, InetAddress.getLoopbackAddress())) {
            int port = server.getLocalPort();
            PortProbeResult result = AsyncTcpPortScanner.probe(LOOPBACK, port, Duration.ofSeconds(2));

            assertEquals(LOOPBACK, result.host());
            assertEquals(port, result.port());
            assertEquals(PortStatus.OPEN, result.status());
            assertTrue(result.isOpen());
            assertNull(result.errorMessage());
            assertTrue(result.latencyMillis() >= 0);
        }
    }

    @Test
    void detectsClosedLoopbackPort() throws IOException {
        int closedPort = findClosedPort();
        PortProbeResult result = AsyncTcpPortScanner.probe(LOOPBACK, closedPort, Duration.ofSeconds(2));

        assertEquals(closedPort, result.port());
        assertFalse(result.isOpen());
        assertTrue(result.status() == PortStatus.CLOSED || result.status() == PortStatus.TIMEOUT);
    }

    @Test
    void scansMultipleOpenAndClosedPortsConcurrentlyAndSortsOutput() throws IOException {
        try (ServerSocket s1 = new ServerSocket(0, 50, InetAddress.getLoopbackAddress());
             ServerSocket s2 = new ServerSocket(0, 50, InetAddress.getLoopbackAddress())) {
            int p1 = s1.getLocalPort();
            int p2 = s2.getLocalPort();
            int closedPort = findClosedPort();

            // Pass unsorted + duplicate ports to verify deduplication & ascending order
            List<Integer> ports = List.of(p2, closedPort, p1, p2);
            TcpPortScanReport report = AsyncTcpPortScanner.scan(LOOPBACK, ports, Duration.ofSeconds(2), 4);

            assertEquals(3, report.results().size());
            assertEquals(2, report.openCount());
            assertTrue(report.openPorts().containsAll(List.of(p1, p2)));
            assertFalse(report.openPorts().contains(closedPort));

            // Verify ascending port sort order
            for (int i = 1; i < report.results().size(); i++) {
                assertTrue(report.results().get(i - 1).port() < report.results().get(i).port());
            }
        }
    }

    @Test
    void executesAsyncScanViaCompletableFuture() throws Exception {
        try (ServerSocket server = new ServerSocket(0, 50, InetAddress.getLoopbackAddress())) {
            int openPort = server.getLocalPort();
            CompletableFuture<TcpPortScanReport> future = AsyncTcpPortScanner.scanAsync(
                    LOOPBACK, List.of(openPort), Duration.ofSeconds(2), 8);

            TcpPortScanReport report = future.get(5, TimeUnit.SECONDS);
            assertEquals(List.of(openPort), report.openPorts());
        }
    }

    @Test
    void scansPortRangeAndHandlesEmptyPortList() throws IOException {
        try (ServerSocket server = new ServerSocket(0, 50, InetAddress.getLoopbackAddress())) {
            int openPort = server.getLocalPort();
            TcpPortScanReport singleRange = AsyncTcpPortScanner.scanRange(
                    LOOPBACK, openPort, openPort, Duration.ofSeconds(2), 2);
            assertEquals(List.of(openPort), singleRange.openPorts());
        }

        TcpPortScanReport emptyReport = AsyncTcpPortScanner.scan(LOOPBACK, List.of(), Duration.ofSeconds(1));
        assertTrue(emptyReport.results().isEmpty());
        assertEquals(0, emptyReport.openCount());
    }

    @Test
    void rejectsInvalidArguments() {
        assertThrows(IllegalArgumentException.class,
                () -> AsyncTcpPortScanner.probe("  ", 80, Duration.ofSeconds(1)));
        assertThrows(IllegalArgumentException.class,
                () -> AsyncTcpPortScanner.probe(LOOPBACK, 0, Duration.ofSeconds(1)));
        assertThrows(IllegalArgumentException.class,
                () -> AsyncTcpPortScanner.probe(LOOPBACK, 65536, Duration.ofSeconds(1)));
        assertThrows(IllegalArgumentException.class,
                () -> AsyncTcpPortScanner.probe(LOOPBACK, 80, Duration.ZERO));
        assertThrows(IllegalArgumentException.class,
                () -> AsyncTcpPortScanner.scan(LOOPBACK, List.of(80), Duration.ofSeconds(1), 0));
        assertThrows(IllegalArgumentException.class,
                () -> AsyncTcpPortScanner.scanRange(LOOPBACK, 100, 50, Duration.ofSeconds(1), 4));
    }

    private static int findClosedPort() throws IOException {
        try (ServerSocket temp = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            return temp.getLocalPort();
        }
    }
}

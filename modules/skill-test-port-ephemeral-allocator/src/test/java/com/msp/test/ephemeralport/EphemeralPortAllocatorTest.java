package com.msp.test.ephemeralport;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class EphemeralPortAllocatorTest {

    @Test
    void allocateTcpPortReturnsValidAndImmediatelyBindablePort() throws IOException {
        int port = EphemeralPortAllocator.allocateTcpPort();
        assertTrue(port >= 1 && port <= 65535);
        assertTrue(EphemeralPortAllocator.isPortAvailable(port));

        try (ServerSocket bound = new ServerSocket()) {
            bound.setReuseAddress(false);
            bound.bind(new InetSocketAddress(InetAddress.getLoopbackAddress(), port));
            assertEquals(port, bound.getLocalPort());
        }
    }

    @Test
    void allocateTcpPortsReturnsDistinctPortsWithoutCollisions() {
        List<Integer> ports = EphemeralPortAllocator.allocateTcpPorts(6);

        assertEquals(6, ports.size());
        Set<Integer> unique = new HashSet<>(ports);
        assertEquals(6, unique.size());
        for (int port : ports) {
            assertTrue(port >= 1 && port <= 65535);
        }
    }

    @Test
    void allocateUdpPortsReturnsDistinctValidPorts() {
        int singleUdp = EphemeralPortAllocator.allocateUdpPort();
        assertTrue(singleUdp >= 1 && singleUdp <= 65535);

        List<Integer> udpPorts = EphemeralPortAllocator.allocateUdpPorts(5);
        assertEquals(5, udpPorts.size());
        assertEquals(5, new HashSet<>(udpPorts).size());
    }

    @Test
    void isPortAvailableDetectsOccupiedTcpAndUdpPorts() throws IOException {
        int tcpPort;
        try (ServerSocket occupied = new ServerSocket()) {
            occupied.setReuseAddress(false);
            occupied.bind(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0));
            tcpPort = occupied.getLocalPort();
            assertFalse(EphemeralPortAllocator.isPortAvailable(tcpPort));
        }
        assertTrue(EphemeralPortAllocator.isPortAvailable(tcpPort));

        int udpPort;
        try (DatagramSocket occupiedUdp = new DatagramSocket(0, InetAddress.getLoopbackAddress())) {
            udpPort = occupiedUdp.getLocalPort();
            assertFalse(EphemeralPortAllocator.isUdpPortAvailable(udpPort));
        }
        assertTrue(EphemeralPortAllocator.isUdpPortAvailable(udpPort));
    }

    @Test
    void allocateTcpPortInRangeReturnsPortWithinBounds() {
        int port = EphemeralPortAllocator.allocateTcpPortInRange(45000, 55000);
        assertTrue(port >= 45000 && port <= 55000);
    }

    @Test
    void invalidArgumentsThrowIllegalArgumentException() {
        assertThrows(IllegalArgumentException.class, () -> EphemeralPortAllocator.allocateTcpPorts(0));
        assertThrows(IllegalArgumentException.class, () -> EphemeralPortAllocator.allocateUdpPorts(-1));
        assertThrows(IllegalArgumentException.class, () -> EphemeralPortAllocator.isPortAvailable(0));
        assertThrows(IllegalArgumentException.class, () -> EphemeralPortAllocator.isPortAvailable(65536));
        assertThrows(IllegalArgumentException.class, () -> EphemeralPortAllocator.isUdpPortAvailable(-5));
        assertThrows(IllegalArgumentException.class, () -> EphemeralPortAllocator.allocateTcpPortInRange(50000, 40000));
    }
}

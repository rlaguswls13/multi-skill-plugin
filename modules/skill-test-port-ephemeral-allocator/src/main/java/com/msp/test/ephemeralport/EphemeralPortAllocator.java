package com.msp.test.ephemeralport;

import java.io.IOException;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Collision-free local loopback TCP and UDP ephemeral port allocator for integration tests.
 * <p>
 * Uses OS-assigned ephemeral ports via {@code ServerSocket(0)} / {@code DatagramSocket(0)} bound strictly
 * to {@link InetAddress#getLoopbackAddress()}, keeping all sockets open simultaneously during batch
 * allocation ({@link #allocateTcpPorts(int)}, {@link #allocateUdpPorts(int)}) to guarantee zero duplicates
 * before closing them cleanly.
 */
public final class EphemeralPortAllocator {

    public static final int MIN_PORT = 1;
    public static final int MAX_PORT = 65535;

    private EphemeralPortAllocator() {
    }

    /**
     * Allocates a single available local loopback TCP ephemeral port and closes the probe socket cleanly.
     *
     * @return available TCP port number in {@code [1, 65535]}
     */
    public static int allocateTcpPort() {
        try (ServerSocket socket = openLoopbackTcpSocket(0)) {
            return socket.getLocalPort();
        } catch (IOException e) {
            throw new PortAllocationException("Failed to allocate ephemeral TCP port", e);
        }
    }

    /**
     * Allocates {@code count} distinct available local loopback TCP ephemeral ports.
     * All probe sockets remain open simultaneously until all {@code count} ports are reserved,
     * eliminating intra-batch collisions before closing all sockets cleanly.
     *
     * @param count number of distinct TCP ports to allocate (must be {@code >= 1})
     * @return immutable list of {@code count} distinct TCP ports
     */
    public static List<Integer> allocateTcpPorts(int count) {
        if (count < 1) {
            throw new IllegalArgumentException("count must be >= 1: " + count);
        }
        List<ServerSocket> sockets = new ArrayList<>(count);
        List<Integer> ports = new ArrayList<>(count);
        try {
            for (int i = 0; i < count; i++) {
                ServerSocket socket = openLoopbackTcpSocket(0);
                sockets.add(socket);
                ports.add(socket.getLocalPort());
            }
            return List.copyOf(ports);
        } catch (IOException e) {
            throw new PortAllocationException("Failed to allocate " + count + " ephemeral TCP ports", e);
        } finally {
            closeAllTcp(sockets);
        }
    }

    /**
     * Allocates a single available local loopback UDP ephemeral port and closes the probe socket cleanly.
     *
     * @return available UDP port number in {@code [1, 65535]}
     */
    public static int allocateUdpPort() {
        try (DatagramSocket socket = openLoopbackUdpSocket(0)) {
            return socket.getLocalPort();
        } catch (IOException e) {
            throw new PortAllocationException("Failed to allocate ephemeral UDP port", e);
        }
    }

    /**
     * Allocates {@code count} distinct available local loopback UDP ephemeral ports.
     *
     * @param count number of distinct UDP ports to allocate (must be {@code >= 1})
     * @return immutable list of {@code count} distinct UDP ports
     */
    public static List<Integer> allocateUdpPorts(int count) {
        if (count < 1) {
            throw new IllegalArgumentException("count must be >= 1: " + count);
        }
        List<DatagramSocket> sockets = new ArrayList<>(count);
        List<Integer> ports = new ArrayList<>(count);
        try {
            for (int i = 0; i < count; i++) {
                DatagramSocket socket = openLoopbackUdpSocket(0);
                sockets.add(socket);
                ports.add(socket.getLocalPort());
            }
            return List.copyOf(ports);
        } catch (IOException e) {
            throw new PortAllocationException("Failed to allocate " + count + " ephemeral UDP ports", e);
        } finally {
            for (DatagramSocket socket : sockets) {
                socket.close();
            }
        }
    }

    /**
     * Checks whether the given TCP port is currently available on the local loopback interface.
     *
     * @param port port number in {@code [1, 65535]}
     * @return {@code true} if binding succeeded, {@code false} if already in use
     */
    public static boolean isPortAvailable(int port) {
        validatePort(port);
        try (ServerSocket socket = new ServerSocket()) {
            socket.setReuseAddress(false);
            socket.bind(new InetSocketAddress(InetAddress.getLoopbackAddress(), port), 1);
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    /**
     * Checks whether the given UDP port is currently available on the local loopback interface.
     *
     * @param port port number in {@code [1, 65535]}
     * @return {@code true} if binding succeeded, {@code false} if already in use
     */
    public static boolean isUdpPortAvailable(int port) {
        validatePort(port);
        try (DatagramSocket socket = new DatagramSocket(null)) {
            socket.setReuseAddress(false);
            socket.bind(new InetSocketAddress(InetAddress.getLoopbackAddress(), port));
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    /**
     * Finds an available local loopback TCP port within {@code [minPort, maxPort]} inclusive.
     */
    public static int allocateTcpPortInRange(int minPort, int maxPort) {
        validatePort(minPort);
        validatePort(maxPort);
        if (minPort > maxPort) {
            throw new IllegalArgumentException("minPort (" + minPort + ") must be <= maxPort (" + maxPort + ")");
        }
        int range = (maxPort - minPort) + 1;
        int startOffset = ThreadLocalRandom.current().nextInt(range);
        for (int i = 0; i < range; i++) {
            int candidate = minPort + ((startOffset + i) % range);
            if (isPortAvailable(candidate)) {
                return candidate;
            }
        }
        throw new PortAllocationException("No available TCP port found in range [" + minPort + ", " + maxPort + "]");
    }

    private static ServerSocket openLoopbackTcpSocket(int port) throws IOException {
        ServerSocket socket = new ServerSocket();
        socket.setReuseAddress(false);
        socket.bind(new InetSocketAddress(InetAddress.getLoopbackAddress(), port), 1);
        return socket;
    }

    private static DatagramSocket openLoopbackUdpSocket(int port) throws IOException {
        DatagramSocket socket = new DatagramSocket(null);
        socket.setReuseAddress(false);
        socket.bind(new InetSocketAddress(InetAddress.getLoopbackAddress(), port));
        return socket;
    }

    private static void closeAllTcp(List<ServerSocket> sockets) {
        for (ServerSocket socket : sockets) {
            try {
                socket.close();
            } catch (IOException ignored) {
                // Best-effort cleanup
            }
        }
    }

    private static void validatePort(int port) {
        if (port < MIN_PORT || port > MAX_PORT) {
            throw new IllegalArgumentException("Port must be in [1, 65535]: " + port);
        }
    }
}

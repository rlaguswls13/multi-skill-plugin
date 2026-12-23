package com.msp.sys.nicinv;

import java.net.Inet4Address;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.SocketException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Collects an inventory of local network interfaces with IPv4/IPv6 addresses,
 * formatted MAC address, MTU, and up/loopback flags.
 */
public final class NetworkInterfaceInventory {

    public record NicInfo(
            String name,
            String displayName,
            boolean up,
            boolean loopback,
            int mtu,
            String macAddress,
            List<String> ipv4Addresses,
            List<String> ipv6Addresses) {}

    private NetworkInterfaceInventory() {
    }

    public static List<NicInfo> collectAll() throws SocketException {
        List<NicInfo> result = new ArrayList<>();
        var ifaces = NetworkInterface.getNetworkInterfaces();
        if (ifaces == null) return List.of();
        for (NetworkInterface nic : Collections.list(ifaces)) {
            List<String> v4 = new ArrayList<>();
            List<String> v6 = new ArrayList<>();
            for (InetAddress addr : Collections.list(nic.getInetAddresses())) {
                if (addr instanceof Inet4Address) {
                    v4.add(addr.getHostAddress());
                } else if (addr instanceof Inet6Address) {
                    v6.add(addr.getHostAddress());
                }
            }
            result.add(new NicInfo(
                    nic.getName(),
                    nic.getDisplayName(),
                    nic.isUp(),
                    nic.isLoopback(),
                    nic.getMTU(),
                    formatMac(nic.getHardwareAddress()),
                    List.copyOf(v4),
                    List.copyOf(v6)
            ));
        }
        return List.copyOf(result);
    }

    public static String formatMac(byte[] hardwareAddress) {
        if (hardwareAddress == null || hardwareAddress.length == 0) {
            return "";
        }
        StringBuilder sb = new StringBuilder(hardwareAddress.length * 3 - 1);
        for (int i = 0; i < hardwareAddress.length; i++) {
            if (i > 0) sb.append(':');
            sb.append(String.format("%02X", hardwareAddress[i] & 0xFF));
        }
        return sb.toString();
    }
}

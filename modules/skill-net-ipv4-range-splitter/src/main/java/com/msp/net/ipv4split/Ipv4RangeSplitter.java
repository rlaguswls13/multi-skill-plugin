package com.msp.net.ipv4split;

import java.util.ArrayList;
import java.util.List;

/**
 * Pure Java 21 IPv4 range-to-CIDR splitter, CIDR expander, and containment checker.
 *
 * <p>Uses unsigned 32-bit arithmetic via {@code long} to handle the full IPv4 space
 * ({@code 0.0.0.0} through {@code 255.255.255.255}) without overflow.</p>
 */
public final class Ipv4RangeSplitter {

    private static final long MAX_IPV4 = 0xFFFFFFFFL;

    private Ipv4RangeSplitter() {
    }

    /**
     * Splits an arbitrary inclusive IPv4 range {@code [startIp, endIp]} into the minimal
     * ordered list of exact CIDR blocks covering the range with zero gaps or overlaps.
     *
     * @param startIp inclusive start IPv4 address (e.g. {@code "192.168.1.1"})
     * @param endIp   inclusive end IPv4 address (e.g. {@code "192.168.1.4"})
     * @return immutable list of CIDR strings in ascending address order
     * @throws IllegalArgumentException if either IP is invalid or {@code startIp > endIp}
     */
    public static List<String> splitRange(String startIp, String endIp) {
        long start = parseIpv4(startIp);
        long end = parseIpv4(endIp);
        if (start > end) {
            throw new IllegalArgumentException(
                    "startIp (" + startIp + ") must be <= endIp (" + endIp + ")");
        }

        List<String> cidrs = new ArrayList<>();
        long current = start;
        while (current <= end) {
            int maxAlignBits = (current == 0L) ? 32 : Math.min(32, Long.numberOfTrailingZeros(current));
            long remaining = end - current + 1L;
            int maxFitBits = 63 - Long.numberOfLeadingZeros(remaining);
            int blockBits = Math.min(maxAlignBits, maxFitBits);
            int prefixLength = 32 - blockBits;

            cidrs.add(formatIpv4(current) + "/" + prefixLength);
            current += (1L << blockBits);
        }
        return List.copyOf(cidrs);
    }

    /**
     * Expands an IPv4 CIDR block (e.g. {@code "192.168.1.0/24"}) into its inclusive
     * network-to-broadcast {@link Ipv4Range}.
     *
     * @param cidr IPv4 CIDR string in {@code a.b.c.d/prefix} format
     * @return expanded {@link Ipv4Range}
     * @throws IllegalArgumentException if the CIDR syntax or prefix length is invalid
     */
    public static Ipv4Range expandCidr(String cidr) {
        if (cidr == null || cidr.isBlank()) {
            throw new IllegalArgumentException("CIDR must not be null or blank");
        }
        int slashIdx = cidr.indexOf('/');
        if (slashIdx <= 0 || slashIdx != cidr.lastIndexOf('/') || slashIdx == cidr.length() - 1) {
            throw new IllegalArgumentException("Invalid IPv4 CIDR format: " + cidr);
        }

        String ipPart = cidr.substring(0, slashIdx);
        String prefixPart = cidr.substring(slashIdx + 1);

        long ip = parseIpv4(ipPart);
        int prefix = parsePrefix(prefixPart);

        long mask = (prefix == 0) ? 0L : (~0L << (32 - prefix)) & MAX_IPV4;
        long network = ip & mask;
        long broadcast = network | (~mask & MAX_IPV4);

        return new Ipv4Range(formatIpv4(network), formatIpv4(broadcast), network, broadcast);
    }

    /**
     * Checks whether the given IPv4 address is contained within the specified CIDR block.
     */
    public static boolean contains(String cidr, String ipv4) {
        return expandCidr(cidr).contains(ipv4);
    }

    /**
     * Checks whether the given IPv4 address lies within the inclusive range {@code [startIp, endIp]}.
     */
    public static boolean containsInRange(String startIp, String endIp, String ipv4) {
        long start = parseIpv4(startIp);
        long end = parseIpv4(endIp);
        if (start > end) {
            throw new IllegalArgumentException(
                    "startIp (" + startIp + ") must be <= endIp (" + endIp + ")");
        }
        long target = parseIpv4(ipv4);
        return target >= start && target <= end;
    }

    /**
     * Strictly parses a dotted-decimal IPv4 address into an unsigned 32-bit {@code long}.
     * Rejects leading zeros (except {@code "0"}), whitespace, and out-of-range octets.
     */
    public static long parseIpv4(String ipv4) {
        if (ipv4 == null || ipv4.isEmpty()) {
            throw new IllegalArgumentException("IPv4 address must not be null or empty");
        }
        int len = ipv4.length();
        long result = 0L;
        int octetCount = 0;
        int idx = 0;

        while (idx < len) {
            if (octetCount == 4) {
                throw new IllegalArgumentException("Invalid IPv4 address (too many octets): " + ipv4);
            }
            int dot = ipv4.indexOf('.', idx);
            int end = (dot == -1) ? len : dot;
            int segLen = end - idx;
            if (segLen < 1 || segLen > 3) {
                throw new IllegalArgumentException("Invalid IPv4 octet length in: " + ipv4);
            }
            if (segLen > 1 && ipv4.charAt(idx) == '0') {
                throw new IllegalArgumentException("Leading zeros not allowed in IPv4 address: " + ipv4);
            }
            int value = 0;
            for (int i = idx; i < end; i++) {
                char c = ipv4.charAt(i);
                if (c < '0' || c > '9') {
                    throw new IllegalArgumentException("Non-digit character in IPv4 address: " + ipv4);
                }
                value = value * 10 + (c - '0');
            }
            if (value > 255) {
                throw new IllegalArgumentException("IPv4 octet out of range (0-255): " + ipv4);
            }
            result = (result << 8) | value;
            octetCount++;

            if (dot == -1) {
                break;
            }
            idx = dot + 1;
            if (idx == len) {
                throw new IllegalArgumentException("Trailing dot in IPv4 address: " + ipv4);
            }
        }

        if (octetCount != 4) {
            throw new IllegalArgumentException("Invalid IPv4 address (expected 4 octets): " + ipv4);
        }
        return result;
    }

    /**
     * Formats an unsigned 32-bit {@code long} into a canonical dotted-decimal IPv4 string.
     */
    public static String formatIpv4(long unsignedIp) {
        if (unsignedIp < 0L || unsignedIp > MAX_IPV4) {
            throw new IllegalArgumentException("Unsigned IPv4 value out of range: " + unsignedIp);
        }
        return ((unsignedIp >>> 24) & 0xFF) + "."
                + ((unsignedIp >>> 16) & 0xFF) + "."
                + ((unsignedIp >>> 8) & 0xFF) + "."
                + (unsignedIp & 0xFF);
    }

    private static int parsePrefix(String prefixPart) {
        if (prefixPart.isEmpty() || prefixPart.length() > 2) {
            throw new IllegalArgumentException("Invalid IPv4 CIDR prefix: " + prefixPart);
        }
        if (prefixPart.length() > 1 && prefixPart.charAt(0) == '0') {
            throw new IllegalArgumentException("Leading zero in CIDR prefix: " + prefixPart);
        }
        int prefix = 0;
        for (int i = 0; i < prefixPart.length(); i++) {
            char c = prefixPart.charAt(i);
            if (c < '0' || c > '9') {
                throw new IllegalArgumentException("Invalid IPv4 CIDR prefix: " + prefixPart);
            }
            prefix = prefix * 10 + (c - '0');
        }
        if (prefix < 0 || prefix > 32) {
            throw new IllegalArgumentException("IPv4 CIDR prefix must be between 0 and 32: " + prefix);
        }
        return prefix;
    }
}

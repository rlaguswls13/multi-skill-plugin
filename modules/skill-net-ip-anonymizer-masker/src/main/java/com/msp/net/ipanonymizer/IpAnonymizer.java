package com.msp.net.ipanonymizer;

import java.util.ArrayList;
import java.util.List;

/**
 * Pure Java 21 GDPR-compliant IPv4 and IPv6 anonymizer/masker with zero DNS lookups.
 *
 * <p>Default masking prefixes follow widely accepted privacy/GDPR guidelines:
 * {@code /24} for IPv4 (zeroes the last octet) and {@code /48} for IPv6 (zeroes the
 * trailing 80 bits and formats output in RFC 5952 canonical compressed lowercase notation).</p>
 */
public final class IpAnonymizer {

    public static final int DEFAULT_IPV4_PREFIX = 24;
    public static final int DEFAULT_IPV6_PREFIX = 48;

    private IpAnonymizer() {
    }

    /**
     * Auto-detects whether {@code ip} is IPv4 or IPv6 and anonymizes it using
     * {@link #DEFAULT_IPV4_PREFIX} ({@code /24}) or {@link #DEFAULT_IPV6_PREFIX} ({@code /48}).
     */
    public static String anonymize(String ip) {
        return anonymize(ip, DEFAULT_IPV4_PREFIX, DEFAULT_IPV6_PREFIX);
    }

    /**
     * Auto-detects whether {@code ip} is IPv4 or IPv6 and applies the respective prefix length.
     */
    public static String anonymize(String ip, int ipv4Prefix, int ipv6Prefix) {
        IpVersion version = detectVersion(ip);
        return switch (version) {
            case IPV4 -> anonymizeIpv4(ip, ipv4Prefix);
            case IPV6 -> anonymizeIpv6(ip, ipv6Prefix);
        };
    }

    /**
     * Masks an IPv4 address by retaining the top {@code prefixLength} bits (0..32)
     * and zeroing all remaining host bits.
     */
    public static String anonymizeIpv4(String ipv4, int prefixLength) {
        if (prefixLength < 0 || prefixLength > 32) {
            throw new IllegalArgumentException("IPv4 prefix length must be between 0 and 32: " + prefixLength);
        }
        byte[] bytes = parseIpv4Bytes(ipv4);
        if (bytes == null) {
            throw new IllegalArgumentException("Invalid IPv4 address: " + ipv4);
        }
        byte[] masked = applyMask(bytes, prefixLength);
        return (masked[0] & 0xFF) + "."
                + (masked[1] & 0xFF) + "."
                + (masked[2] & 0xFF) + "."
                + (masked[3] & 0xFF);
    }

    /**
     * Masks an IPv6 address (full, compressed {@code ::}, or IPv4-mapped) by retaining
     * the top {@code prefixLength} bits (0..128) and formatting the result in RFC 5952
     * canonical compressed lowercase form.
     */
    public static String anonymizeIpv6(String ipv6, int prefixLength) {
        if (prefixLength < 0 || prefixLength > 128) {
            throw new IllegalArgumentException("IPv6 prefix length must be between 0 and 128: " + prefixLength);
        }
        byte[] bytes = parseIpv6Bytes(ipv6);
        if (bytes == null) {
            throw new IllegalArgumentException("Invalid IPv6 address: " + ipv6);
        }
        byte[] masked = applyMask(bytes, prefixLength);
        return formatIpv6Canonical(masked);
    }

    /**
     * Returns {@code true} if {@code ip} is a syntactically valid IPv4 or IPv6 literal.
     * Never performs DNS resolution.
     */
    public static boolean isValidIp(String ip) {
        return isValidIpv4(ip) || isValidIpv6(ip);
    }

    /**
     * Returns {@code true} if {@code ip} is a strictly valid dotted-decimal IPv4 literal.
     */
    public static boolean isValidIpv4(String ip) {
        return parseIpv4Bytes(ip) != null;
    }

    /**
     * Returns {@code true} if {@code ip} is a strictly valid IPv6 literal.
     */
    public static boolean isValidIpv6(String ip) {
        return parseIpv6Bytes(ip) != null;
    }

    /**
     * Detects whether {@code ip} is {@link IpVersion#IPV4} or {@link IpVersion#IPV6}.
     *
     * @throws IllegalArgumentException if {@code ip} is neither valid IPv4 nor valid IPv6
     */
    public static IpVersion detectVersion(String ip) {
        if (isValidIpv4(ip)) {
            return IpVersion.IPV4;
        }
        if (isValidIpv6(ip)) {
            return IpVersion.IPV6;
        }
        throw new IllegalArgumentException("Invalid IPv4/IPv6 address: " + ip);
    }

    private static byte[] applyMask(byte[] bytes, int prefixLength) {
        byte[] masked = new byte[bytes.length];
        int fullBytes = prefixLength / 8;
        int remBits = prefixLength % 8;

        for (int i = 0; i < bytes.length; i++) {
            if (i < fullBytes) {
                masked[i] = bytes[i];
            } else if (i == fullBytes && remBits > 0) {
                int mask = (0xFF << (8 - remBits)) & 0xFF;
                masked[i] = (byte) (bytes[i] & mask);
            } else {
                masked[i] = 0;
            }
        }
        return masked;
    }

    private static byte[] parseIpv4Bytes(String ipv4) {
        if (ipv4 == null || ipv4.isEmpty()) {
            return null;
        }
        byte[] bytes = new byte[4];
        int len = ipv4.length();
        int octetCount = 0;
        int idx = 0;

        while (idx < len) {
            if (octetCount == 4) {
                return null;
            }
            int dot = ipv4.indexOf('.', idx);
            int end = (dot == -1) ? len : dot;
            int segLen = end - idx;
            if (segLen < 1 || segLen > 3) {
                return null;
            }
            if (segLen > 1 && ipv4.charAt(idx) == '0') {
                return null;
            }
            int value = 0;
            for (int i = idx; i < end; i++) {
                char c = ipv4.charAt(i);
                if (c < '0' || c > '9') {
                    return null;
                }
                value = value * 10 + (c - '0');
            }
            if (value > 255) {
                return null;
            }
            bytes[octetCount++] = (byte) value;
            if (dot == -1) {
                break;
            }
            idx = dot + 1;
            if (idx == len) {
                return null;
            }
        }
        return octetCount == 4 ? bytes : null;
    }

    private static byte[] parseIpv6Bytes(String ipv6) {
        if (ipv6 == null || ipv6.length() < 2) {
            return null;
        }
        // Reject leading or trailing single colon (only "::" is valid at boundaries)
        if ((ipv6.startsWith(":") && !ipv6.startsWith("::"))
                || (ipv6.endsWith(":") && !ipv6.endsWith("::"))) {
            return null;
        }

        // Handle optional embedded IPv4 suffix (e.g., "::ffff:192.0.2.128")
        int[] trailingHextets = null;
        String hexPart = ipv6;
        if (ipv6.indexOf('.') >= 0) {
            int lastColon = ipv6.lastIndexOf(':');
            if (lastColon < 0) {
                return null;
            }
            byte[] v4 = parseIpv4Bytes(ipv6.substring(lastColon + 1));
            if (v4 == null) {
                return null;
            }
            trailingHextets = new int[]{
                    ((v4[0] & 0xFF) << 8) | (v4[1] & 0xFF),
                    ((v4[2] & 0xFF) << 8) | (v4[3] & 0xFF)
            };
            hexPart = ipv6.substring(0, lastColon);
            // If hexPart ends with ":", it came from "::192.0.2.1" -> restore "::"
            if (hexPart.endsWith(":")) {
                hexPart = hexPart + ":";
            } else if (hexPart.isEmpty()) {
                return null;
            }
        }

        int targetHextets = (trailingHextets == null) ? 8 : 6;
        int doubleColonIdx = hexPart.indexOf("::");
        if (doubleColonIdx >= 0 && hexPart.indexOf("::", doubleColonIdx + 2) >= 0) {
            return null; // Multiple "::" occurrences
        }

        int[] hextets = new int[8];
        if (doubleColonIdx >= 0) {
            String leftStr = hexPart.substring(0, doubleColonIdx);
            String rightStr = hexPart.substring(doubleColonIdx + 2);

            List<Integer> left = parseHextetGroup(leftStr);
            List<Integer> right = parseHextetGroup(rightStr);
            if (left == null || right == null) {
                return null;
            }
            int missing = targetHextets - left.size() - right.size();
            if (missing < 1) {
                return null;
            }
            int pos = 0;
            for (int h : left) {
                hextets[pos++] = h;
            }
            pos += missing; // zeroes
            for (int h : right) {
                hextets[pos++] = h;
            }
        } else {
            List<Integer> all = parseHextetGroup(hexPart);
            if (all == null || all.size() != targetHextets) {
                return null;
            }
            for (int i = 0; i < targetHextets; i++) {
                hextets[i] = all.get(i);
            }
        }

        if (trailingHextets != null) {
            hextets[6] = trailingHextets[0];
            hextets[7] = trailingHextets[1];
        }

        byte[] out = new byte[16];
        for (int i = 0; i < 8; i++) {
            out[i * 2] = (byte) ((hextets[i] >>> 8) & 0xFF);
            out[i * 2 + 1] = (byte) (hextets[i] & 0xFF);
        }
        return out;
    }

    private static List<Integer> parseHextetGroup(String group) {
        if (group.isEmpty()) {
            return List.of();
        }
        if (group.startsWith(":") || group.endsWith(":")) {
            return null;
        }
        String[] parts = group.split(":", -1);
        List<Integer> result = new ArrayList<>(parts.length);
        for (String part : parts) {
            if (part.isEmpty() || part.length() > 4) {
                return null;
            }
            int value = 0;
            for (int i = 0; i < part.length(); i++) {
                int digit = Character.digit(part.charAt(i), 16);
                if (digit < 0) {
                    return null;
                }
                value = (value << 4) | digit;
            }
            result.add(value);
        }
        return result;
    }

    private static String formatIpv6Canonical(byte[] bytes) {
        int[] hextets = new int[8];
        for (int i = 0; i < 8; i++) {
            hextets[i] = ((bytes[i * 2] & 0xFF) << 8) | (bytes[i * 2 + 1] & 0xFF);
        }

        // RFC 5952: compress the longest run of >= 2 consecutive zero hextets (first wins tie)
        int bestStart = -1;
        int bestLen = 0;
        int curStart = -1;
        int curLen = 0;
        for (int i = 0; i < 8; i++) {
            if (hextets[i] == 0) {
                if (curStart == -1) {
                    curStart = i;
                    curLen = 1;
                } else {
                    curLen++;
                }
                if (curLen > bestLen) {
                    bestStart = curStart;
                    bestLen = curLen;
                }
            } else {
                curStart = -1;
                curLen = 0;
            }
        }
        if (bestLen < 2) {
            bestStart = -1;
            bestLen = 0;
        }

        StringBuilder sb = new StringBuilder(39);
        for (int i = 0; i < 8; i++) {
            if (i == bestStart) {
                sb.append("::");
                i += bestLen - 1;
                continue;
            }
            if (i > 0 && (bestStart == -1 || i != bestStart + bestLen)) {
                sb.append(':');
            }
            sb.append(Integer.toHexString(hextets[i]));
        }
        return sb.toString();
    }
}

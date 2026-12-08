package com.msp.net.portrange;

import java.util.ArrayList;
import java.util.List;

/**
 * Pure Java 21 parser for comma-separated TCP/UDP port specifications
 * (e.g. {@code "80,443,8000-8080"}) with automatic range coalescing,
 * strict {@code 1..65535} validation, containment lookup, and canonical formatting.
 */
public final class PortRangeListParser {

    private PortRangeListParser() {
    }

    /**
     * Parses a port specification string (e.g. {@code "443, 80, 8000-8080, 8081"})
     * into a sorted, coalesced {@link PortRangeList}.
     *
     * @throws IllegalArgumentException if the specification is null, blank, or contains invalid ports/ranges
     */
    public static PortRangeList parse(String spec) {
        if (spec == null || spec.isBlank()) {
            throw new IllegalArgumentException("Port specification must not be null or blank");
        }
        String[] tokens = spec.split(",", -1);
        List<PortRange> raw = new ArrayList<>(tokens.length);

        for (String token : tokens) {
            String trimmed = token.trim();
            if (trimmed.isEmpty()) {
                throw new IllegalArgumentException("Empty token in port specification: " + spec);
            }
            int dashIdx = trimmed.indexOf('-');
            if (dashIdx == -1) {
                int port = parsePort(trimmed);
                raw.add(new PortRange(port, port));
            } else {
                if (dashIdx == 0 || dashIdx != trimmed.lastIndexOf('-') || dashIdx == trimmed.length() - 1) {
                    throw new IllegalArgumentException("Invalid port range token '" + trimmed + "' in: " + spec);
                }
                int start = parsePort(trimmed.substring(0, dashIdx).trim());
                int end = parsePort(trimmed.substring(dashIdx + 1).trim());
                raw.add(new PortRange(start, end));
            }
        }
        return PortRangeList.coalesce(raw);
    }

    /**
     * Parses and returns the canonical coalesced port specification string.
     */
    public static String normalize(String spec) {
        return parse(spec).toCanonicalString();
    }

    /**
     * Checks whether {@code port} is covered by the given port specification string.
     */
    public static boolean contains(String spec, int port) {
        return parse(spec).contains(port);
    }

    /**
     * Returns {@code true} if the specification string is syntactically and numerically valid.
     */
    public static boolean isValid(String spec) {
        try {
            parse(spec);
            return true;
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }

    private static int parsePort(String token) {
        if (token.isEmpty() || token.length() > 5) {
            throw new IllegalArgumentException("Invalid port number: " + token);
        }
        if (token.charAt(0) == '0') {
            throw new IllegalArgumentException("Port number must not be zero or have leading zeros: " + token);
        }
        int value = 0;
        for (int i = 0; i < token.length(); i++) {
            char c = token.charAt(i);
            if (c < '0' || c > '9') {
                throw new IllegalArgumentException("Non-digit character in port number: " + token);
            }
            value = value * 10 + (c - '0');
        }
        if (value < PortRange.MIN_PORT || value > PortRange.MAX_PORT) {
            throw new IllegalArgumentException("Port number out of range (1..65535): " + value);
        }
        return value;
    }
}

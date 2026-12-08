package com.msp.http.traceparent;

import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.Objects;

/**
 * Immutable W3C Trace Context {@code traceparent} header model ({@code 00-<32hex>-<16hex>-<2hex>})
 * with strict validation, random generation, and child span derivation.
 */
public record TraceParent(
        String version,
        String traceId,
        String parentId,
        int traceFlags
) {
    public static final String VERSION_00 = "00";
    public static final int FLAG_SAMPLED = 0x01;
    private static final String ALL_ZERO_TRACE_ID = "00000000000000000000000000000000";
    private static final String ALL_ZERO_PARENT_ID = "0000000000000000";

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final HexFormat HEX = HexFormat.of();

    public TraceParent {
        Objects.requireNonNull(version, "version");
        Objects.requireNonNull(traceId, "traceId");
        Objects.requireNonNull(parentId, "parentId");
        if (!isLowerHex(version, 2) || "ff".equals(version)) {
            throw new IllegalArgumentException("Invalid traceparent version: " + version);
        }
        if (!isLowerHex(traceId, 32) || ALL_ZERO_TRACE_ID.equals(traceId)) {
            throw new IllegalArgumentException("Invalid traceId (must be 32 lowercase hex, non-zero): " + traceId);
        }
        if (!isLowerHex(parentId, 16) || ALL_ZERO_PARENT_ID.equals(parentId)) {
            throw new IllegalArgumentException("Invalid parentId (must be 16 lowercase hex, non-zero): " + parentId);
        }
        if (traceFlags < 0 || traceFlags > 0xFF) {
            throw new IllegalArgumentException("traceFlags must be in [0x00, 0xFF], got: " + traceFlags);
        }
    }

    /**
     * Parses and validates a W3C {@code traceparent} header string.
     */
    public static TraceParent parse(String header) {
        if (header == null || header.isBlank()) {
            throw new IllegalArgumentException("traceparent header must not be null or blank");
        }
        String trimmed = header.trim();
        String[] parts = trimmed.split("-", -1);
        if (parts.length < 4) {
            throw new IllegalArgumentException("Invalid traceparent format: " + header);
        }
        String version = parts[0];
        if (!isLowerHex(version, 2) || "ff".equals(version)) {
            throw new IllegalArgumentException("Invalid traceparent version: " + version);
        }
        if (VERSION_00.equals(version) && parts.length != 4) {
            throw new IllegalArgumentException("Version 00 traceparent must have exactly 4 parts: " + header);
        }
        String traceId = parts[1];
        String parentId = parts[2];
        String flagsHex = parts[3];
        if (!isLowerHex(flagsHex, 2)) {
            throw new IllegalArgumentException("Invalid trace-flags (must be 2 lowercase hex): " + flagsHex);
        }
        int flags = Integer.parseInt(flagsHex, 16);
        return new TraceParent(version, traceId, parentId, flags);
    }

    /**
     * Returns {@code true} if the header is a valid W3C {@code traceparent}.
     */
    public static boolean isValid(String header) {
        try {
            parse(header);
            return true;
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }

    /**
     * Generates a fresh W3C {@code traceparent} with random non-zero traceId and parentId.
     */
    public static TraceParent generate(boolean sampled) {
        return new TraceParent(
                VERSION_00,
                randomNonZeroHex(16),
                randomNonZeroHex(8),
                sampled ? FLAG_SAMPLED : 0x00
        );
    }

    /**
     * Derives a child span preserving {@code traceId} and {@code traceFlags} with a fresh {@code parentId}.
     */
    public TraceParent createChild() {
        return new TraceParent(VERSION_00, traceId, randomNonZeroHex(8), traceFlags);
    }

    /**
     * Derives a child span preserving {@code traceId} with an explicit sampled flag.
     */
    public TraceParent createChild(boolean sampled) {
        int newFlags = sampled ? (traceFlags | FLAG_SAMPLED) : (traceFlags & ~FLAG_SAMPLED);
        return new TraceParent(VERSION_00, traceId, randomNonZeroHex(8), newFlags);
    }

    public boolean isSampled() {
        return (traceFlags & FLAG_SAMPLED) == FLAG_SAMPLED;
    }

    public String toHeaderValue() {
        return String.format("%s-%s-%s-%02x", version, traceId, parentId, traceFlags);
    }

    private static String randomNonZeroHex(int byteLength) {
        byte[] bytes = new byte[byteLength];
        while (true) {
            RANDOM.nextBytes(bytes);
            boolean nonZero = false;
            for (byte b : bytes) {
                if (b != 0) {
                    nonZero = true;
                    break;
                }
            }
            if (nonZero) {
                return HEX.formatHex(bytes);
            }
        }
    }

    private static boolean isLowerHex(String s, int expectedLength) {
        if (s == null || s.length() != expectedLength) {
            return false;
        }
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            boolean hex = (c >= '0' && c <= '9') || (c >= 'a' && c <= 'f');
            if (!hex) {
                return false;
            }
        }
        return true;
    }
}

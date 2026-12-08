package com.msp.time.hlc;

import java.time.Instant;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Immutable Hybrid Logical Clock (HLC) timestamp composed of:
 * <ul>
 *   <li>48-bit unsigned physical epoch milliseconds ({@code 0 .. 0xFFFF_FFFF_FFFFL})</li>
 *   <li>16-bit unsigned logical counter ({@code 0 .. 0xFFFF})</li>
 *   <li>Node identifier for deterministic total ordering across distributed nodes</li>
 * </ul>
 */
public record HlcTimestamp(long physicalTimeMs, int logicalCounter, String nodeId)
        implements Comparable<HlcTimestamp> {

    public static final long MAX_PHYSICAL_MS = 0xFFFF_FFFF_FFFFL;
    public static final int MAX_LOGICAL_COUNTER = 0xFFFF;
    private static final Pattern NODE_ID_PATTERN = Pattern.compile("^[A-Za-z0-9._-]{1,64}$");

    public HlcTimestamp {
        if (physicalTimeMs < 0 || physicalTimeMs > MAX_PHYSICAL_MS) {
            throw new IllegalArgumentException("physicalTimeMs out of 48-bit range: " + physicalTimeMs);
        }
        if (logicalCounter < 0 || logicalCounter > MAX_LOGICAL_COUNTER) {
            throw new IllegalArgumentException("logicalCounter out of 16-bit range: " + logicalCounter);
        }
        if (nodeId == null || !NODE_ID_PATTERN.matcher(nodeId).matches()) {
            throw new IllegalArgumentException(
                    "nodeId must match [A-Za-z0-9._-]{1,64}: " + nodeId);
        }
    }

    /**
     * Packs the 48-bit physical time and 16-bit logical counter into a single 64-bit value.
     */
    public long toPacked64() {
        return (physicalTimeMs << 16) | (logicalCounter & 0xFFFFL);
    }

    public Instant toInstant() {
        return Instant.ofEpochMilli(physicalTimeMs);
    }

    /**
     * Encodes as lexicographically sortable compact hex: {@code <12-hex-physical><4-hex-logical>:<nodeId>}.
     */
    public String toCompactHex() {
        return String.format(Locale.ROOT, "%012X%04X:%s", physicalTimeMs, logicalCounter, nodeId);
    }

    /**
     * Encodes as human-readable ISO-8601 string: {@code <ISO-instant>|<4-hex-logical>|<nodeId>}.
     */
    public String toIsoString() {
        return String.format(Locale.ROOT, "%s|%04X|%s", Instant.ofEpochMilli(physicalTimeMs), logicalCounter, nodeId);
    }

    /**
     * Decodes a timestamp produced by {@link #toCompactHex()}.
     */
    public static HlcTimestamp fromCompactHex(String encoded) {
        if (encoded == null || encoded.isBlank()) {
            throw new IllegalArgumentException("Encoded HLC hex must not be null or blank");
        }
        int sep = encoded.indexOf(':');
        if (sep != 16 || sep == encoded.length() - 1) {
            throw new IllegalArgumentException("Invalid compact HLC hex format: " + encoded);
        }
        String hexPart = encoded.substring(0, 16);
        String node = encoded.substring(17);
        try {
            long physical = Long.parseUnsignedLong(hexPart.substring(0, 12), 16);
            int logical = Integer.parseInt(hexPart.substring(12, 16), 16);
            return new HlcTimestamp(physical, logical, node);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Invalid hex digits in HLC timestamp: " + encoded, e);
        }
    }

    /**
     * Decodes a timestamp produced by {@link #toIsoString()}.
     */
    public static HlcTimestamp fromIsoString(String encoded) {
        if (encoded == null || encoded.isBlank()) {
            throw new IllegalArgumentException("Encoded HLC ISO string must not be null or blank");
        }
        String[] parts = encoded.split("\\|", -1);
        if (parts.length != 3 || parts[1].length() != 4) {
            throw new IllegalArgumentException("Invalid ISO HLC format: " + encoded);
        }
        try {
            long physical = Instant.parse(parts[0]).toEpochMilli();
            int logical = Integer.parseInt(parts[1], 16);
            return new HlcTimestamp(physical, logical, parts[2]);
        } catch (RuntimeException e) {
            throw new IllegalArgumentException("Failed to parse ISO HLC timestamp: " + encoded, e);
        }
    }

    @Override
    public int compareTo(HlcTimestamp other) {
        Objects.requireNonNull(other, "other must not be null");
        int cmp = Long.compare(this.physicalTimeMs, other.physicalTimeMs);
        if (cmp != 0) {
            return cmp;
        }
        cmp = Integer.compare(this.logicalCounter, other.logicalCounter);
        if (cmp != 0) {
            return cmp;
        }
        return this.nodeId.compareTo(other.nodeId);
    }
}

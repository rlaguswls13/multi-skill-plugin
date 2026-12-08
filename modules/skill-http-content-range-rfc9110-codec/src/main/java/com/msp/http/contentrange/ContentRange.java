package com.msp.http.contentrange;

import java.util.Locale;
import java.util.Objects;
import java.util.OptionalLong;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pure Java 21 RFC 9110 §14.4 {@code Content-Range} parser, validator, and response header builder.
 * Supports all three standard forms:
 * <ul>
 *     <li>Satisfied range with known length: {@code bytes 0-499/1234} (HTTP 206)</li>
 *     <li>Satisfied range with unknown length: {@code bytes 0-499/*} (HTTP 206)</li>
 *     <li>Unsatisfied range: {@code bytes *\/1234} (HTTP 416)</li>
 * </ul>
 *
 * @param unit           range unit token (lowercased, typically {@code "bytes"})
 * @param firstBytePos   inclusive start position, or {@code null} when unsatisfied ({@code *})
 * @param lastBytePos    inclusive end position, or {@code null} when unsatisfied ({@code *})
 * @param completeLength total representation length, or {@code null} when unknown ({@code *})
 */
public record ContentRange(
        String unit,
        Long firstBytePos,
        Long lastBytePos,
        Long completeLength
) {

    private static final Pattern UNIT_PATTERN = Pattern.compile("^[A-Za-z0-9!#$%&'*+\\-.^_`|~]+$");
    private static final Pattern HEADER_PATTERN = Pattern.compile(
            "^\\s*([A-Za-z0-9!#$%&'*+\\-.^_`|~]+)\\s+(?:(\\d+)-(\\d+)|\\*)/(\\d+|\\*)\\s*$"
    );

    public ContentRange {
        Objects.requireNonNull(unit, "unit must not be null");
        String normUnit = unit.trim().toLowerCase(Locale.ROOT);
        if (normUnit.isEmpty() || !UNIT_PATTERN.matcher(normUnit).matches()) {
            throw new IllegalArgumentException("Invalid range unit: '" + unit + "'");
        }
        unit = normUnit;

        boolean hasFirst = firstBytePos != null;
        boolean hasLast = lastBytePos != null;
        if (hasFirst != hasLast) {
            throw new IllegalArgumentException("firstBytePos and lastBytePos must both be present or both be null");
        }

        if (hasFirst) {
            if (firstBytePos < 0 || lastBytePos < 0) {
                throw new IllegalArgumentException("Range positions must be >= 0");
            }
            if (firstBytePos > lastBytePos) {
                throw new IllegalArgumentException(
                        "firstBytePos (" + firstBytePos + ") must be <= lastBytePos (" + lastBytePos + ")");
            }
            if (completeLength != null) {
                if (completeLength <= 0) {
                    throw new IllegalArgumentException("completeLength must be > 0 for a satisfied range");
                }
                if (lastBytePos >= completeLength) {
                    throw new IllegalArgumentException(
                            "lastBytePos (" + lastBytePos + ") must be < completeLength (" + completeLength + ")");
                }
            }
        } else {
            // Unsatisfied range: bytes */complete-length (RFC 9110 forbids bytes */*)
            if (completeLength == null) {
                throw new IllegalArgumentException("Unsatisfied Content-Range must specify completeLength ('*/*' is invalid)");
            }
            if (completeLength < 0) {
                throw new IllegalArgumentException("completeLength must be >= 0");
            }
        }
    }

    /**
     * Creates a satisfied {@code bytes} range with known total length ({@code bytes first-last/total}).
     */
    public static ContentRange bytes(long firstPos, long lastPos, long completeLength) {
        return new ContentRange("bytes", firstPos, lastPos, completeLength);
    }

    /**
     * Creates a satisfied {@code bytes} range with unknown total length ({@code bytes first-last/*}).
     */
    public static ContentRange bytesUnknownLength(long firstPos, long lastPos) {
        return new ContentRange("bytes", firstPos, lastPos, null);
    }

    /**
     * Creates an unsatisfied {@code bytes} range for HTTP 416 responses ({@code bytes *\/total}).
     */
    public static ContentRange unsatisfiedBytes(long completeLength) {
        return new ContentRange("bytes", null, null, completeLength);
    }

    /**
     * Evaluates a client's requested inclusive byte range against the actual representation length,
     * clamping {@code requestedEnd} to {@code totalLength - 1} or returning an unsatisfied 416 range.
     */
    public static ContentRange forByteRangeRequest(long requestedStart, long requestedEnd, long totalLength) {
        if (totalLength < 0) {
            throw new IllegalArgumentException("totalLength must be >= 0");
        }
        if (totalLength == 0 || requestedStart < 0 || requestedStart >= totalLength || requestedEnd < requestedStart) {
            return unsatisfiedBytes(totalLength);
        }
        long effectiveEnd = Math.min(requestedEnd, totalLength - 1);
        return bytes(requestedStart, effectiveEnd, totalLength);
    }

    /**
     * Parses an RFC 9110 {@code Content-Range} header value.
     *
     * @throws IllegalArgumentException if syntax or semantic bounds are invalid
     */
    public static ContentRange parse(String headerValue) {
        if (headerValue == null || headerValue.isBlank()) {
            throw new IllegalArgumentException("Content-Range header must not be blank");
        }
        Matcher m = HEADER_PATTERN.matcher(headerValue);
        if (!m.matches()) {
            throw new IllegalArgumentException("Malformed Content-Range header: '" + headerValue + "'");
        }
        String unit = m.group(1);
        String firstStr = m.group(2);
        String lastStr = m.group(3);
        String totalStr = m.group(4);

        try {
            Long first = firstStr != null ? Long.parseLong(firstStr) : null;
            Long last = lastStr != null ? Long.parseLong(lastStr) : null;
            Long total = "*".equals(totalStr) ? null : Long.parseLong(totalStr);
            return new ContentRange(unit, first, last, total);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Numeric overflow in Content-Range header: '" + headerValue + "'", e);
        }
    }

    /**
     * Returns {@code true} if the given header string is a syntactically and semantically valid RFC 9110 {@code Content-Range}.
     */
    public static boolean isValid(String headerValue) {
        try {
            parse(headerValue);
            return true;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    public boolean isSatisfied() {
        return firstBytePos != null;
    }

    public boolean isUnsatisfied() {
        return firstBytePos == null;
    }

    public boolean isCompleteLengthUnknown() {
        return completeLength == null;
    }

    /**
     * Returns the number of bytes covered by this partial range ({@code last - first + 1}),
     * or empty if this is an unsatisfied range.
     */
    public OptionalLong rangeLength() {
        if (isUnsatisfied()) {
            return OptionalLong.empty();
        }
        return OptionalLong.of(Math.addExact(Math.subtractExact(lastBytePos, firstBytePos), 1L));
    }

    /**
     * Returns {@code 206} (Partial Content) for satisfied ranges and {@code 416} (Range Not Satisfiable) for unsatisfied ranges.
     */
    public int suggestedHttpStatus() {
        return isSatisfied() ? 206 : 416;
    }

    /**
     * Formats this {@code Content-Range} into a standard HTTP response header value.
     */
    public String toHeaderValue() {
        String rangePart = isUnsatisfied() ? "*" : firstBytePos + "-" + lastBytePos;
        String lengthPart = completeLength == null ? "*" : Long.toString(completeLength);
        return unit + " " + rangePart + "/" + lengthPart;
    }
}

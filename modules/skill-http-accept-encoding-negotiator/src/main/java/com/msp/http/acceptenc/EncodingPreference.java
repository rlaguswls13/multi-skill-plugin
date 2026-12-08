package com.msp.http.acceptenc;

import java.util.Locale;
import java.util.Objects;

/**
 * Represents a single content-coding preference parsed from an RFC 9110 {@code Accept-Encoding} header.
 *
 * @param coding        normalized lowercase content-coding token (e.g. {@code br}, {@code zstd}, {@code gzip}, {@code *})
 * @param quality       q-value in {@code [0.0, 1.0]} where {@code 0.0} explicitly excludes the coding
 * @param originalOrder zero-based declaration order in the header
 */
public record EncodingPreference(String coding, double quality, int originalOrder) {

    public EncodingPreference {
        Objects.requireNonNull(coding, "coding must not be null");
        String normalized = normalizeCoding(coding);
        if (normalized.isEmpty()) {
            throw new IllegalArgumentException("coding must not be blank");
        }
        if (Double.isNaN(quality) || quality < 0.0 || quality > 1.0) {
            throw new IllegalArgumentException("quality must be in [0.0, 1.0], got: " + quality);
        }
        if (originalOrder < 0) {
            throw new IllegalArgumentException("originalOrder must be >= 0");
        }
        coding = normalized;
    }

    /**
     * Normalizes content-coding aliases per RFC 9110 §8.4.1 / §8.4.3 ({@code x-gzip} -> {@code gzip},
     * {@code x-compress} -> {@code compress}) and lowercases the token.
     */
    public static String normalizeCoding(String raw) {
        if (raw == null) {
            return "";
        }
        String lower = raw.trim().toLowerCase(Locale.ROOT);
        return switch (lower) {
            case "x-gzip" -> "gzip";
            case "x-compress" -> "compress";
            default -> lower;
        };
    }

    public boolean isWildcard() {
        return "*".equals(coding);
    }

    public boolean isExcluded() {
        return quality == 0.0;
    }
}

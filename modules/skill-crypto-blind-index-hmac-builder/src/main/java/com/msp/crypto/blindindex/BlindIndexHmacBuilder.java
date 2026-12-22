package com.msp.crypto.blindindex;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

/**
 * Truncated HMAC-SHA256 Blind Index builder for exact and prefix/n-gram searching
 * over encrypted database columns without exposing plaintext values.
 */
public final class BlindIndexHmacBuilder {

    public enum Normalizer {
        EXACT,
        LOWERCASE_TRIM,
        DIGITS_ONLY,
        EMAIL_CANONICAL
    }

    private final byte[] indexKey;
    private final int outputBytes;

    public BlindIndexHmacBuilder(byte[] indexKey, int outputBytes) {
        Objects.requireNonNull(indexKey, "indexKey cannot be null");
        if (indexKey.length < 16) {
            throw new IllegalArgumentException("indexKey must be at least 16 bytes");
        }
        if (outputBytes < 4 || outputBytes > 32) {
            throw new IllegalArgumentException("outputBytes must be between 4 and 32");
        }
        this.indexKey = Arrays.copyOf(indexKey, indexKey.length);
        this.outputBytes = outputBytes;
    }

    public BlindIndexHmacBuilder(byte[] indexKey) {
        this(indexKey, 16);
    }

    public String buildIndex(String columnContext, String value, Normalizer normalizer) {
        Objects.requireNonNull(columnContext, "columnContext cannot be null");
        Objects.requireNonNull(value, "value cannot be null");
        String normalized = normalize(value, normalizer == null ? Normalizer.EXACT : normalizer);
        return hmacHex(columnContext, normalized);
    }

    public List<String> buildPrefixIndexes(String columnContext, String value, Normalizer normalizer, int minPrefixLen, int maxPrefixLen) {
        Objects.requireNonNull(columnContext, "columnContext cannot be null");
        Objects.requireNonNull(value, "value cannot be null");
        if (minPrefixLen <= 0 || maxPrefixLen < minPrefixLen) {
            throw new IllegalArgumentException("Invalid prefix length range");
        }
        String normalized = normalize(value, normalizer == null ? Normalizer.LOWERCASE_TRIM : normalizer);
        Set<String> hashes = new LinkedHashSet<>();
        int limit = Math.min(maxPrefixLen, normalized.length());
        for (int len = minPrefixLen; len <= limit; len++) {
            hashes.add(hmacHex(columnContext + ":prefix:" + len, normalized.substring(0, len)));
        }
        return List.copyOf(hashes);
    }

    public static String normalize(String value, Normalizer normalizer) {
        return switch (normalizer) {
            case EXACT -> value;
            case LOWERCASE_TRIM -> value.trim().toLowerCase(Locale.ROOT);
            case DIGITS_ONLY -> value.replaceAll("\\D+", "");
            case EMAIL_CANONICAL -> {
                String trimmed = value.trim().toLowerCase(Locale.ROOT);
                int at = trimmed.indexOf('@');
                if (at <= 0) {
                    yield trimmed;
                }
                String local = trimmed.substring(0, at);
                String domain = trimmed.substring(at + 1);
                int plus = local.indexOf('+');
                if (plus >= 0) {
                    local = local.substring(0, plus);
                }
                yield local + "@" + domain;
            }
        };
    }

    private String hmacHex(String domain, String input) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(indexKey, "HmacSHA256"));
            mac.update(domain.getBytes(StandardCharsets.UTF_8));
            mac.update((byte) 0x1F);
            mac.update(input.getBytes(StandardCharsets.UTF_8));
            byte[] full = mac.doFinal();
            byte[] truncated = Arrays.copyOf(full, outputBytes);
            return HexFormat.of().formatHex(truncated);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HMAC-SHA256 unavailable", e);
        }
    }
}

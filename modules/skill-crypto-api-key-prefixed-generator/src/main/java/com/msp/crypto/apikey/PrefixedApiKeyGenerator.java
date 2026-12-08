package com.msp.crypto.apikey;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.zip.CRC32;

/**
 * Pure Java 21 Stripe-style prefixed API key generator and offline constant-time checksum validator.
 * Key format: {@code <prefix>_<base62_random_payload>_<8_char_hex_checksum>}
 * Example: {@code sk_live_9aK4mZ2xQp7Lr8Tv3Bn6Wj1Cy5Hd0Fe4_a1b2c3d4}
 */
public final class PrefixedApiKeyGenerator {

    private static final String BASE62_ALPHABET =
            "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz";
    private static final Pattern PREFIX_PATTERN = Pattern.compile("^[a-z][a-z0-9_]{1,31}$");
    private static final Pattern BASE62_PATTERN = Pattern.compile("^[0-9A-Za-z]+$");
    private static final Pattern CHECKSUM_PATTERN = Pattern.compile("^[0-9a-f]{8}$");
    private static final int DEFAULT_RANDOM_LENGTH = 32;
    private static final int MIN_RANDOM_LENGTH = 16;
    private static final int MAX_RANDOM_LENGTH = 128;
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final HexFormat HEX = HexFormat.of();

    private PrefixedApiKeyGenerator() {
    }

    /**
     * Generates a prefixed API key with 32 Base62 random characters (~190 bits of entropy)
     * and an 8-character truncated SHA-256 checksum.
     */
    public static String generate(String prefix) {
        return generate(prefix, DEFAULT_RANDOM_LENGTH, ChecksumAlgorithm.SHA256_TRUNCATED);
    }

    /**
     * Generates a prefixed API key with custom random payload length (16..128) and checksum algorithm.
     */
    public static String generate(String prefix, int randomLength, ChecksumAlgorithm checksumAlgorithm) {
        validatePrefix(prefix);
        Objects.requireNonNull(checksumAlgorithm, "checksumAlgorithm must not be null");
        if (randomLength < MIN_RANDOM_LENGTH || randomLength > MAX_RANDOM_LENGTH) {
            throw new IllegalArgumentException(
                    "randomLength must be between " + MIN_RANDOM_LENGTH + " and " + MAX_RANDOM_LENGTH
                            + ", got: " + randomLength);
        }

        StringBuilder payload = new StringBuilder(randomLength);
        for (int i = 0; i < randomLength; i++) {
            int idx = SECURE_RANDOM.nextInt(BASE62_ALPHABET.length());
            payload.append(BASE62_ALPHABET.charAt(idx));
        }

        String body = prefix + "_" + payload;
        String checksum = computeChecksum(body, checksumAlgorithm);
        return body + "_" + checksum;
    }

    /**
     * Parses a prefixed API key into its {@code prefix}, {@code payload}, and {@code checksum}.
     * Multi-segment prefixes containing underscores (such as {@code sk_live} or {@code pk_test}) are supported
     * by splitting from the trailing two underscore delimiters.
     */
    public static Optional<ParsedApiKey> parse(String apiKey) {
        if (apiKey == null || apiKey.isBlank()) {
            return Optional.empty();
        }
        int lastUnderscore = apiKey.lastIndexOf('_');
        if (lastUnderscore <= 0 || lastUnderscore == apiKey.length() - 1) {
            return Optional.empty();
        }
        int secondLastUnderscore = apiKey.lastIndexOf('_', lastUnderscore - 1);
        if (secondLastUnderscore <= 0) {
            return Optional.empty();
        }

        String prefix = apiKey.substring(0, secondLastUnderscore);
        String payload = apiKey.substring(secondLastUnderscore + 1, lastUnderscore);
        String checksum = apiKey.substring(lastUnderscore + 1);

        if (!PREFIX_PATTERN.matcher(prefix).matches()
                || payload.length() < MIN_RANDOM_LENGTH
                || !BASE62_PATTERN.matcher(payload).matches()
                || !CHECKSUM_PATTERN.matcher(checksum).matches()) {
            return Optional.empty();
        }
        return Optional.of(new ParsedApiKey(prefix, payload, checksum, apiKey));
    }

    /**
     * Performs offline constant-time checksum verification using {@link ChecksumAlgorithm#SHA256_TRUNCATED}.
     */
    public static boolean verify(String apiKey) {
        return verify(apiKey, ChecksumAlgorithm.SHA256_TRUNCATED);
    }

    /**
     * Performs offline constant-time checksum verification using the specified algorithm.
     */
    public static boolean verify(String apiKey, ChecksumAlgorithm checksumAlgorithm) {
        Objects.requireNonNull(checksumAlgorithm, "checksumAlgorithm must not be null");
        return validate(apiKey, null, checksumAlgorithm).valid();
    }

    /**
     * Validates API key format, optional expected prefix, and offline checksum in constant time.
     */
    public static ApiKeyValidationResult validate(
            String apiKey, String expectedPrefix, ChecksumAlgorithm checksumAlgorithm) {
        Objects.requireNonNull(checksumAlgorithm, "checksumAlgorithm must not be null");

        Optional<ParsedApiKey> parsedOpt = parse(apiKey);
        if (parsedOpt.isEmpty()) {
            return ApiKeyValidationResult.fail(null, "MALFORMED_FORMAT");
        }
        ParsedApiKey parsed = parsedOpt.get();

        if (expectedPrefix != null && !expectedPrefix.equals(parsed.prefix())) {
            return ApiKeyValidationResult.fail(parsed.prefix(), "PREFIX_MISMATCH");
        }

        String body = parsed.prefix() + "_" + parsed.payload();
        String expectedChecksum = computeChecksum(body, checksumAlgorithm);
        boolean match = MessageDigest.isEqual(
                expectedChecksum.getBytes(StandardCharsets.US_ASCII),
                parsed.checksum().getBytes(StandardCharsets.US_ASCII));

        if (!match) {
            return ApiKeyValidationResult.fail(parsed.prefix(), "INVALID_CHECKSUM");
        }
        return ApiKeyValidationResult.ok(parsed.prefix());
    }

    private static void validatePrefix(String prefix) {
        if (prefix == null || !PREFIX_PATTERN.matcher(prefix).matches() || prefix.endsWith("_")) {
            throw new IllegalArgumentException(
                    "prefix must match ^[a-z][a-z0-9_]{1,31}$ and must not end with '_', got: " + prefix);
        }
    }

    private static String computeChecksum(String body, ChecksumAlgorithm algorithm) {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        return switch (algorithm) {
            case SHA256_TRUNCATED -> {
                try {
                    byte[] digest = MessageDigest.getInstance("SHA-256").digest(bytes);
                    yield HEX.formatHex(digest, 0, 4);
                } catch (NoSuchAlgorithmException e) {
                    throw new IllegalStateException("SHA-256 not available", e);
                }
            }
            case CRC32 -> {
                CRC32 crc32 = new CRC32();
                crc32.update(bytes);
                yield String.format("%08x", crc32.getValue() & 0xFFFFFFFFL);
            }
        };
    }
}

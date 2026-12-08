package com.msp.crypto.hotp;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.Objects;

/**
 * Pure Java 21 implementation of RFC 4226 HMAC-Based One-Time Password (HOTP)
 * with dynamic truncation, HMAC-SHA1/SHA256 support, and constant-time look-ahead verification.
 */
public final class HotpGenerator {

    private static final int[] DIGITS_POWER = {
            1, 10, 100, 1_000, 10_000, 100_000, 1_000_000, 10_000_000, 100_000_000
    };

    private HotpGenerator() {
    }

    /**
     * Generates a 6-digit RFC 4226 HMAC-SHA1 HOTP code for the given counter.
     */
    public static String generate(byte[] secret, long counter) {
        return generate(secret, counter, HotpConfig.DEFAULT);
    }

    /**
     * Generates an HOTP code using the specified algorithm and digit count (6..8).
     */
    public static String generate(byte[] secret, long counter, int digits, HotpAlgorithm algorithm) {
        return generate(secret, counter, new HotpConfig(algorithm, digits));
    }

    /**
     * Generates an HOTP code using the provided {@link HotpConfig}.
     */
    public static String generate(byte[] secret, long counter, HotpConfig config) {
        validateSecretAndCounter(secret, counter);
        Objects.requireNonNull(config, "config must not be null");

        byte[] counterBytes = ByteBuffer.allocate(8).putLong(counter).array();
        byte[] hmac = computeHmac(secret, counterBytes, config.algorithm());

        // RFC 4226 Section 5.3 Dynamic Truncation
        int offset = hmac[hmac.length - 1] & 0x0F;
        int binary = ((hmac[offset] & 0x7F) << 24)
                | ((hmac[offset + 1] & 0xFF) << 16)
                | ((hmac[offset + 2] & 0xFF) << 8)
                | (hmac[offset + 3] & 0xFF);

        int otp = binary % DIGITS_POWER[config.digits()];
        String raw = Integer.toString(otp);
        if (raw.length() < config.digits()) {
            return "0".repeat(config.digits() - raw.length()) + raw;
        }
        return raw;
    }

    /**
     * Verifies a 6-digit HMAC-SHA1 HOTP code across {@code [currentCounter, currentCounter + lookAheadWindow]}.
     */
    public static HotpVerificationResult verify(
            byte[] secret, long currentCounter, String code, int lookAheadWindow) {
        return verify(secret, currentCounter, code, lookAheadWindow, HotpConfig.DEFAULT);
    }

    /**
     * Verifies an HOTP code across {@code [currentCounter, currentCounter + lookAheadWindow]}
     * using constant-time byte equality.
     */
    public static HotpVerificationResult verify(
            byte[] secret, long currentCounter, String code, int lookAheadWindow, HotpConfig config) {
        validateSecretAndCounter(secret, currentCounter);
        Objects.requireNonNull(config, "config must not be null");
        if (lookAheadWindow < 0) {
            throw new IllegalArgumentException("lookAheadWindow must be >= 0, got: " + lookAheadWindow);
        }
        if (code == null || code.length() != config.digits()) {
            return HotpVerificationResult.rejected(currentCounter);
        }

        byte[] providedBytes = code.getBytes(StandardCharsets.US_ASCII);
        for (int drift = 0; drift <= lookAheadWindow; drift++) {
            long candidateCounter = currentCounter + drift;
            String expected = generate(secret, candidateCounter, config);
            byte[] expectedBytes = expected.getBytes(StandardCharsets.US_ASCII);
            if (MessageDigest.isEqual(expectedBytes, providedBytes)) {
                return HotpVerificationResult.matched(candidateCounter);
            }
        }
        return HotpVerificationResult.rejected(currentCounter);
    }

    private static void validateSecretAndCounter(byte[] secret, long counter) {
        if (secret == null || secret.length == 0) {
            throw new IllegalArgumentException("secret must not be null or empty");
        }
        if (counter < 0) {
            throw new IllegalArgumentException("counter must be >= 0, got: " + counter);
        }
    }

    private static byte[] computeHmac(byte[] secret, byte[] data, HotpAlgorithm algorithm) {
        try {
            Mac mac = Mac.getInstance(algorithm.macAlgorithm());
            mac.init(new SecretKeySpec(secret, algorithm.macAlgorithm()));
            return mac.doFinal(data);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Failed to compute " + algorithm.macAlgorithm(), e);
        }
    }
}

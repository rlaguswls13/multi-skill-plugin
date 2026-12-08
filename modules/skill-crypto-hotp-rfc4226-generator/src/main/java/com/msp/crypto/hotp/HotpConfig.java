package com.msp.crypto.hotp;

import java.util.Objects;

/**
 * Configuration for RFC 4226 HOTP generation and verification.
 */
public record HotpConfig(HotpAlgorithm algorithm, int digits) {

    public static final HotpConfig DEFAULT = new HotpConfig(HotpAlgorithm.HMAC_SHA1, 6);

    public HotpConfig {
        Objects.requireNonNull(algorithm, "algorithm must not be null");
        if (digits < 6 || digits > 8) {
            throw new IllegalArgumentException("digits must be between 6 and 8, got: " + digits);
        }
    }
}

package com.msp.crypto.hotp;

/**
 * Supported HMAC algorithms for counter-based HOTP generation.
 */
public enum HotpAlgorithm {
    HMAC_SHA1("HmacSHA1"),
    HMAC_SHA256("HmacSHA256");

    private final String macAlgorithm;

    HotpAlgorithm(String macAlgorithm) {
        this.macAlgorithm = macAlgorithm;
    }

    public String macAlgorithm() {
        return macAlgorithm;
    }
}

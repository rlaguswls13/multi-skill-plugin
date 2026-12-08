package com.msp.crypto.hkdf;

/**
 * Supported HMAC algorithms for RFC 5869 HKDF.
 */
public enum HkdfAlgorithm {
    HMAC_SHA256("HmacSHA256", 32),
    HMAC_SHA512("HmacSHA512", 64);

    private final String macAlgorithm;
    private final int hashLengthBytes;

    HkdfAlgorithm(String macAlgorithm, int hashLengthBytes) {
        this.macAlgorithm = macAlgorithm;
        this.hashLengthBytes = hashLengthBytes;
    }

    public String macAlgorithm() {
        return macAlgorithm;
    }

    public int hashLengthBytes() {
        return hashLengthBytes;
    }

    public int maxOutputLengthBytes() {
        return 255 * hashLengthBytes;
    }
}

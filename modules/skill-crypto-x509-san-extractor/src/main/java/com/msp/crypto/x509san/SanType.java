package com.msp.crypto.x509san;

/**
 * Supported X.509 Subject Alternative Name (SAN) general name types and CN fallback.
 */
public enum SanType {
    EMAIL(1),
    DNS(2),
    URI(6),
    IP(7),
    CN_FALLBACK(-1);

    private final int tagNumber;

    SanType(int tagNumber) {
        this.tagNumber = tagNumber;
    }

    public int tagNumber() {
        return tagNumber;
    }
}

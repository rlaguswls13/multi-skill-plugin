package com.msp.crypto.envelope;

import java.util.Arrays;

/**
 * Immutable representation of a Data Encryption Key (DEK) wrapped by a Key Encryption Key (KEK).
 */
public record WrappedDek(String keyId, byte[] wrappedKey) {

    public WrappedDek {
        if (keyId == null || keyId.isBlank()) {
            throw new IllegalArgumentException("keyId must not be null or blank");
        }
        if (wrappedKey == null || wrappedKey.length == 0) {
            throw new IllegalArgumentException("wrappedKey must not be null or empty");
        }
        wrappedKey = Arrays.copyOf(wrappedKey, wrappedKey.length);
    }

    @Override
    public byte[] wrappedKey() {
        return Arrays.copyOf(wrappedKey, wrappedKey.length);
    }
}

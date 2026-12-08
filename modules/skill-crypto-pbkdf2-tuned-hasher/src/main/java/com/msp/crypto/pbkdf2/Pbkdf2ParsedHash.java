package com.msp.crypto.pbkdf2;

import java.util.Arrays;

/**
 * Parsed components of a PHC-formatted PBKDF2-HMAC-SHA512 hash string.
 */
public record Pbkdf2ParsedHash(int iterations, byte[] salt, byte[] hash) {

    public Pbkdf2ParsedHash {
        if (iterations < 1) {
            throw new IllegalArgumentException("iterations must be positive");
        }
        if (salt == null || salt.length == 0) {
            throw new IllegalArgumentException("salt must not be null or empty");
        }
        if (hash == null || hash.length == 0) {
            throw new IllegalArgumentException("hash must not be null or empty");
        }
        salt = Arrays.copyOf(salt, salt.length);
        hash = Arrays.copyOf(hash, hash.length);
    }

    @Override
    public byte[] salt() {
        return Arrays.copyOf(salt, salt.length);
    }

    @Override
    public byte[] hash() {
        return Arrays.copyOf(hash, hash.length);
    }
}

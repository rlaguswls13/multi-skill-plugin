package com.msp.crypto.pbkdf2;

/**
 * Immutable configuration for PBKDF2-HMAC-SHA512 password hashing.
 */
public record Pbkdf2Config(int iterations, int saltLengthBytes, int hashLengthBytes) {

    public static final int DEFAULT_ITERATIONS = 210_000;
    public static final int DEFAULT_SALT_LENGTH_BYTES = 16;
    public static final int DEFAULT_HASH_LENGTH_BYTES = 32;

    public static final int MIN_ITERATIONS = 10_000;
    public static final int MAX_ITERATIONS = 10_000_000;
    public static final int MIN_SALT_LENGTH_BYTES = 16;
    public static final int MIN_HASH_LENGTH_BYTES = 32;

    public Pbkdf2Config {
        if (iterations < MIN_ITERATIONS || iterations > MAX_ITERATIONS) {
            throw new IllegalArgumentException(
                    "iterations must be between " + MIN_ITERATIONS + " and " + MAX_ITERATIONS + ", got " + iterations);
        }
        if (saltLengthBytes < MIN_SALT_LENGTH_BYTES) {
            throw new IllegalArgumentException(
                    "saltLengthBytes must be at least " + MIN_SALT_LENGTH_BYTES + ", got " + saltLengthBytes);
        }
        if (hashLengthBytes < MIN_HASH_LENGTH_BYTES) {
            throw new IllegalArgumentException(
                    "hashLengthBytes must be at least " + MIN_HASH_LENGTH_BYTES + ", got " + hashLengthBytes);
        }
    }

    public static Pbkdf2Config defaultConfig() {
        return new Pbkdf2Config(DEFAULT_ITERATIONS, DEFAULT_SALT_LENGTH_BYTES, DEFAULT_HASH_LENGTH_BYTES);
    }

    public static Pbkdf2Config withIterations(int iterations) {
        return new Pbkdf2Config(iterations, DEFAULT_SALT_LENGTH_BYTES, DEFAULT_HASH_LENGTH_BYTES);
    }
}

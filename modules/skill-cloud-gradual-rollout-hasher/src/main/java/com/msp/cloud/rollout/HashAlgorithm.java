package com.msp.cloud.rollout;

/**
 * Supported deterministic hashing algorithms for rollout bucketing.
 */
public enum HashAlgorithm {
    /** Cryptographic SHA-256 hash using the top 32 unsigned bits. */
    SHA_256,
    /** Fast non-cryptographic MurmurHash3 (x86 32-bit) hash. */
    MURMUR3_32
}

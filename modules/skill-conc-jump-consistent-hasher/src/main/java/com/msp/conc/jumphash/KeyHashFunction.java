package com.msp.conc.jumphash;

/**
 * 64-bit string-to-long key hash functions supported by {@link JumpConsistentHasher}.
 */
public enum KeyHashFunction {
    /**
     * Fast non-cryptographic 64-bit FNV-1a hash over UTF-8 bytes.
     */
    FNV1A_64,

    /**
     * Cryptographic SHA-256 hash truncated to its first 64 bits (big-endian).
     */
    SHA256_64
}

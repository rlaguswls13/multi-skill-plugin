package com.msp.crypto.apikey;

/**
 * Offline checksum algorithm appended to prefixed API keys.
 */
public enum ChecksumAlgorithm {
    /**
     * First 4 bytes (8 lowercase hex chars) of SHA-256 over {@code <prefix>_<payload>}.
     */
    SHA256_TRUNCATED,
    /**
     * 32-bit IEEE CRC32 (8 lowercase hex chars) over {@code <prefix>_<payload>}.
     */
    CRC32
}

package com.msp.bin.fnvhash;

import java.nio.charset.StandardCharsets;
import java.util.Objects;

/**
 * Pure Java FNV-1a (32-bit &amp; 64-bit) and fast 64-bit avalanche mixer hash functions.
 */
public final class Fnv1aHashLite {

    private static final int FNV32_OFFSET = 0x811c9dc5;
    private static final int FNV32_PRIME = 0x01000193;

    private static final long FNV64_OFFSET = 0xcbf29ce484222325L;
    private static final long FNV64_PRIME = 0x100000001b3L;

    private static final long K0 = 0xc3a5c85c97cb3127L;
    private static final long K1 = 0xb492b66fbe98f273L;

    private Fnv1aHashLite() {
    }

    public static int fnv1a32(byte[] data) {
        Objects.requireNonNull(data, "data");
        int hash = FNV32_OFFSET;
        for (byte b : data) {
            hash ^= (b & 0xFF);
            hash *= FNV32_PRIME;
        }
        return hash;
    }

    public static int fnv1a32(String utf8) {
        return fnv1a32(Objects.requireNonNull(utf8, "utf8").getBytes(StandardCharsets.UTF_8));
    }

    public static long fnv1a64(byte[] data) {
        Objects.requireNonNull(data, "data");
        long hash = FNV64_OFFSET;
        for (byte b : data) {
            hash ^= (b & 0xFFL);
            hash *= FNV64_PRIME;
        }
        return hash;
    }

    public static long fnv1a64(String utf8) {
        return fnv1a64(Objects.requireNonNull(utf8, "utf8").getBytes(StandardCharsets.UTF_8));
    }

    /** Fast 64-bit City-inspired block hash with strong avalanche mixing. */
    public static long cityHash64Lite(byte[] data) {
        Objects.requireNonNull(data, "data");
        long h = (data.length * K0) ^ K1;
        int i = 0;
        while (i + 8 <= data.length) {
            long k = 0L;
            for (int j = 0; j < 8; j++) {
                k |= (data[i + j] & 0xFFL) << (j * 8);
            }
            k *= K0;
            k = Long.rotateLeft(k, 31);
            k *= K1;
            h ^= k;
            h = Long.rotateLeft(h, 27) * 5 + 0x52dce729L;
            i += 8;
        }
        long tail = 0L;
        for (int j = 0; i + j < data.length; j++) {
            tail |= (data[i + j] & 0xFFL) << (j * 8);
        }
        if (i < data.length) {
            h ^= tail * K1;
        }
        h ^= (h >>> 33);
        h *= 0xff51afd7ed558ccdL;
        h ^= (h >>> 33);
        h *= 0xc4ceb9fe1a85ec53L;
        h ^= (h >>> 33);
        return h;
    }
}

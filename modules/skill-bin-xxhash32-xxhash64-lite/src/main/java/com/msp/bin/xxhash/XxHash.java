package com.msp.bin.xxhash;

import java.nio.charset.StandardCharsets;
import java.util.Objects;

/**
 * Pure Java 21 implementation of Yann Collet's xxHash32 and xxHash64
 * fast non-cryptographic hash algorithms with seed support.
 */
public final class XxHash {

    // xxHash32 primes
    private static final int PRIME32_1 = 0x9E3779B1;
    private static final int PRIME32_2 = 0x85EBCA77;
    private static final int PRIME32_3 = 0xC2B2AE3D;
    private static final int PRIME32_4 = 0x27D4EB2F;
    private static final int PRIME32_5 = 0x165667B1;

    // xxHash64 primes
    private static final long PRIME64_1 = 0x9E3779B185EBCA87L;
    private static final long PRIME64_2 = 0xC2B2AE3D27D4EB4FL;
    private static final long PRIME64_3 = 0x165667B19E3779F9L;
    private static final long PRIME64_4 = 0x85EBCA77C2B2AE63L;
    private static final long PRIME64_5 = 0x27D4EB2F165667C5L;

    private XxHash() {
    }

    /**
     * Computes xxHash32 with seed {@code 0}.
     */
    public static int hash32(byte[] data) {
        Objects.requireNonNull(data, "data must not be null");
        return hash32(data, 0, data.length, 0);
    }

    /**
     * Computes xxHash32 with the given {@code seed}.
     */
    public static int hash32(byte[] data, int seed) {
        Objects.requireNonNull(data, "data must not be null");
        return hash32(data, 0, data.length, seed);
    }

    /**
     * Computes xxHash32 over a UTF-8 string with the given {@code seed}.
     */
    public static int hash32(String text, int seed) {
        Objects.requireNonNull(text, "text must not be null");
        byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        return hash32(bytes, 0, bytes.length, seed);
    }

    /**
     * Computes xxHash32 over {@code data[offset .. offset + length)} with the given {@code seed}.
     */
    public static int hash32(byte[] data, int offset, int length, int seed) {
        validateSlice(data, offset, length);
        int end = offset + length;
        int pos = offset;
        int h32;

        if (length >= 16) {
            int limit = end - 16;
            int v1 = seed + PRIME32_1 + PRIME32_2;
            int v2 = seed + PRIME32_2;
            int v3 = seed;
            int v4 = seed - PRIME32_1;

            do {
                v1 = round32(v1, readIntLE(data, pos));
                pos += 4;
                v2 = round32(v2, readIntLE(data, pos));
                pos += 4;
                v3 = round32(v3, readIntLE(data, pos));
                pos += 4;
                v4 = round32(v4, readIntLE(data, pos));
                pos += 4;
            } while (pos <= limit);

            h32 = Integer.rotateLeft(v1, 1)
                    + Integer.rotateLeft(v2, 7)
                    + Integer.rotateLeft(v3, 12)
                    + Integer.rotateLeft(v4, 18);
        } else {
            h32 = seed + PRIME32_5;
        }

        h32 += length;

        while (pos + 4 <= end) {
            h32 += readIntLE(data, pos) * PRIME32_3;
            h32 = Integer.rotateLeft(h32, 17) * PRIME32_4;
            pos += 4;
        }

        while (pos < end) {
            h32 += (data[pos] & 0xFF) * PRIME32_5;
            h32 = Integer.rotateLeft(h32, 11) * PRIME32_1;
            pos++;
        }

        h32 ^= (h32 >>> 15);
        h32 *= PRIME32_2;
        h32 ^= (h32 >>> 13);
        h32 *= PRIME32_3;
        h32 ^= (h32 >>> 16);

        return h32;
    }

    /**
     * Returns the 8-character lowercase hexadecimal string of xxHash32.
     */
    public static String hash32Hex(byte[] data, int seed) {
        return String.format("%08x", hash32(data, seed));
    }

    /**
     * Computes xxHash64 with seed {@code 0L}.
     */
    public static long hash64(byte[] data) {
        Objects.requireNonNull(data, "data must not be null");
        return hash64(data, 0, data.length, 0L);
    }

    /**
     * Computes xxHash64 with the given {@code seed}.
     */
    public static long hash64(byte[] data, long seed) {
        Objects.requireNonNull(data, "data must not be null");
        return hash64(data, 0, data.length, seed);
    }

    /**
     * Computes xxHash64 over a UTF-8 string with the given {@code seed}.
     */
    public static long hash64(String text, long seed) {
        Objects.requireNonNull(text, "text must not be null");
        byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        return hash64(bytes, 0, bytes.length, seed);
    }

    /**
     * Computes xxHash64 over {@code data[offset .. offset + length)} with the given {@code seed}.
     */
    public static long hash64(byte[] data, int offset, int length, long seed) {
        validateSlice(data, offset, length);
        int end = offset + length;
        int pos = offset;
        long h64;

        if (length >= 32) {
            int limit = end - 32;
            long v1 = seed + PRIME64_1 + PRIME64_2;
            long v2 = seed + PRIME64_2;
            long v3 = seed;
            long v4 = seed - PRIME64_1;

            do {
                v1 = round64(v1, readLongLE(data, pos));
                pos += 8;
                v2 = round64(v2, readLongLE(data, pos));
                pos += 8;
                v3 = round64(v3, readLongLE(data, pos));
                pos += 8;
                v4 = round64(v4, readLongLE(data, pos));
                pos += 8;
            } while (pos <= limit);

            h64 = Long.rotateLeft(v1, 1)
                    + Long.rotateLeft(v2, 7)
                    + Long.rotateLeft(v3, 12)
                    + Long.rotateLeft(v4, 18);
            h64 = mergeRound64(h64, v1);
            h64 = mergeRound64(h64, v2);
            h64 = mergeRound64(h64, v3);
            h64 = mergeRound64(h64, v4);
        } else {
            h64 = seed + PRIME64_5;
        }

        h64 += length;

        while (pos + 8 <= end) {
            long k1 = round64(0L, readLongLE(data, pos));
            h64 ^= k1;
            h64 = Long.rotateLeft(h64, 27) * PRIME64_1 + PRIME64_4;
            pos += 8;
        }

        while (pos + 4 <= end) {
            long k1 = (readIntLE(data, pos) & 0xFFFFFFFFL) * PRIME64_1;
            h64 ^= k1;
            h64 = Long.rotateLeft(h64, 23) * PRIME64_2 + PRIME64_3;
            pos += 4;
        }

        while (pos < end) {
            h64 ^= (data[pos] & 0xFFL) * PRIME64_5;
            h64 = Long.rotateLeft(h64, 11) * PRIME64_1;
            pos++;
        }

        h64 ^= (h64 >>> 33);
        h64 *= PRIME64_2;
        h64 ^= (h64 >>> 29);
        h64 *= PRIME64_3;
        h64 ^= (h64 >>> 32);

        return h64;
    }

    /**
     * Returns the 16-character lowercase hexadecimal string of xxHash64.
     */
    public static String hash64Hex(byte[] data, long seed) {
        return String.format("%016x", hash64(data, seed));
    }

    private static int round32(int acc, int input) {
        acc += input * PRIME32_2;
        acc = Integer.rotateLeft(acc, 13);
        acc *= PRIME32_1;
        return acc;
    }

    private static long round64(long acc, long input) {
        acc += input * PRIME64_2;
        acc = Long.rotateLeft(acc, 31);
        acc *= PRIME64_1;
        return acc;
    }

    private static long mergeRound64(long acc, long val) {
        val = round64(0L, val);
        acc ^= val;
        acc = acc * PRIME64_1 + PRIME64_4;
        return acc;
    }

    private static int readIntLE(byte[] buf, int pos) {
        return (buf[pos] & 0xFF)
                | ((buf[pos + 1] & 0xFF) << 8)
                | ((buf[pos + 2] & 0xFF) << 16)
                | ((buf[pos + 3] & 0xFF) << 24);
    }

    private static long readLongLE(byte[] buf, int pos) {
        return (buf[pos] & 0xFFL)
                | ((buf[pos + 1] & 0xFFL) << 8)
                | ((buf[pos + 2] & 0xFFL) << 16)
                | ((buf[pos + 3] & 0xFFL) << 24)
                | ((buf[pos + 4] & 0xFFL) << 32)
                | ((buf[pos + 5] & 0xFFL) << 40)
                | ((buf[pos + 6] & 0xFFL) << 48)
                | ((buf[pos + 7] & 0xFFL) << 56);
    }

    private static void validateSlice(byte[] data, int offset, int length) {
        Objects.requireNonNull(data, "data must not be null");
        if (offset < 0 || length < 0 || offset > data.length - length) {
            throw new IllegalArgumentException(
                    "Invalid slice: offset=" + offset + ", length=" + length + ", data.length=" + data.length);
        }
    }
}

package com.msp.crypto.siphash24;

import java.nio.charset.StandardCharsets;
import java.util.Objects;

/**
 * Pure Java 21 implementation of SipHash-2-4 (64-bit output) keyed pseudorandom function
 * for Hash-DoS protection and fast short-message MACs.
 */
public final class SipHash24 {

    private static final long C0 = 0x736f6d6570736575L;
    private static final long C1 = 0x646f72616e646f6dL;
    private static final long C2 = 0x6c7967656e657261L;
    private static final long C3 = 0x7465646279746573L;

    private final long k0;
    private final long k1;

    public SipHash24(byte[] key16) {
        Objects.requireNonNull(key16, "key16");
        if (key16.length != 16) {
            throw new IllegalArgumentException("SipHash-2-4 requires a 16-byte key, got " + key16.length);
        }
        this.k0 = readLe64(key16, 0);
        this.k1 = readLe64(key16, 8);
    }

    public SipHash24(long k0, long k1) {
        this.k0 = k0;
        this.k1 = k1;
    }

    public static long hash(byte[] key16, byte[] input) {
        return new SipHash24(key16).hash(input);
    }

    public long hash(String utf8) {
        Objects.requireNonNull(utf8, "utf8");
        return hash(utf8.getBytes(StandardCharsets.UTF_8));
    }

    public String hashHex(byte[] input) {
        return String.format("%016x", hash(input));
    }

    public long hash(byte[] input) {
        Objects.requireNonNull(input, "input");
        long v0 = C0 ^ k0;
        long v1 = C1 ^ k1;
        long v2 = C2 ^ k0;
        long v3 = C3 ^ k1;

        int len = input.length;
        int fullBlocks = len / 8;
        int offset = 0;

        for (int i = 0; i < fullBlocks; i++) {
            long m = readLe64(input, offset);
            offset += 8;
            v3 ^= m;
            for (int r = 0; r < 2; r++) {
                v0 += v1; v1 = Long.rotateLeft(v1, 13); v1 ^= v0; v0 = Long.rotateLeft(v0, 32);
                v2 += v3; v3 = Long.rotateLeft(v3, 16); v3 ^= v2;
                v0 += v3; v3 = Long.rotateLeft(v3, 21); v3 ^= v0;
                v2 += v1; v1 = Long.rotateLeft(v1, 17); v1 ^= v2; v2 = Long.rotateLeft(v2, 32);
            }
            v0 ^= m;
        }

        long b = ((long) (len & 0xff)) << 56;
        int remaining = len & 7;
        for (int i = remaining - 1; i >= 0; i--) {
            b |= ((long) (input[offset + i] & 0xff)) << (i * 8);
        }

        v3 ^= b;
        for (int r = 0; r < 2; r++) {
            v0 += v1; v1 = Long.rotateLeft(v1, 13); v1 ^= v0; v0 = Long.rotateLeft(v0, 32);
            v2 += v3; v3 = Long.rotateLeft(v3, 16); v3 ^= v2;
            v0 += v3; v3 = Long.rotateLeft(v3, 21); v3 ^= v0;
            v2 += v1; v1 = Long.rotateLeft(v1, 17); v1 ^= v2; v2 = Long.rotateLeft(v2, 32);
        }
        v0 ^= b;

        v2 ^= 0xffL;
        for (int r = 0; r < 4; r++) {
            v0 += v1; v1 = Long.rotateLeft(v1, 13); v1 ^= v0; v0 = Long.rotateLeft(v0, 32);
            v2 += v3; v3 = Long.rotateLeft(v3, 16); v3 ^= v2;
            v0 += v3; v3 = Long.rotateLeft(v3, 21); v3 ^= v0;
            v2 += v1; v1 = Long.rotateLeft(v1, 17); v1 ^= v2; v2 = Long.rotateLeft(v2, 32);
        }

        return v0 ^ v1 ^ v2 ^ v3;
    }

    private static long readLe64(byte[] data, int off) {
        return ((long) data[off] & 0xffL)
                | (((long) data[off + 1] & 0xffL) << 8)
                | (((long) data[off + 2] & 0xffL) << 16)
                | (((long) data[off + 3] & 0xffL) << 24)
                | (((long) data[off + 4] & 0xffL) << 32)
                | (((long) data[off + 5] & 0xffL) << 40)
                | (((long) data[off + 6] & 0xffL) << 48)
                | (((long) data[off + 7] & 0xffL) << 56);
    }
}

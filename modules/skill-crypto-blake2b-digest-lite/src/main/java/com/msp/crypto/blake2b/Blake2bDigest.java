package com.msp.crypto.blake2b;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.Objects;

/**
 * Pure Java 21 RFC 7693 BLAKE2b cryptographic hash and keyed MAC (1..64 byte output, zero dependencies).
 */
public final class Blake2bDigest {

    private static final long[] IV = {
            0x6a09e667f3bcc908L, 0xbb67ae8584caa73bL,
            0x3c6ef372fe94f82bL, 0xa54ff53a5f1d36f1L,
            0x510e527fade682d1L, 0x9b05688c2b3e6c1fL,
            0x1f83d9abfb41bd6bL, 0x5be0cd19137e2179L
    };

    private static final int[][] SIGMA = {
            {0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15},
            {14, 10, 4, 8, 9, 15, 13, 6, 1, 12, 0, 2, 11, 7, 5, 3},
            {11, 8, 12, 0, 5, 2, 15, 13, 10, 14, 3, 6, 7, 1, 9, 4},
            {7, 9, 3, 1, 13, 12, 11, 14, 2, 6, 5, 10, 4, 0, 15, 8},
            {9, 0, 5, 7, 2, 4, 10, 15, 14, 1, 11, 12, 6, 8, 3, 13},
            {2, 12, 6, 10, 0, 11, 8, 3, 4, 13, 7, 5, 15, 14, 1, 9},
            {12, 5, 1, 15, 14, 13, 4, 10, 0, 7, 6, 3, 9, 2, 8, 11},
            {13, 11, 7, 14, 12, 1, 3, 9, 5, 0, 15, 4, 8, 6, 2, 10},
            {6, 15, 14, 9, 11, 3, 0, 8, 12, 2, 13, 7, 1, 4, 10, 5},
            {10, 2, 8, 4, 7, 6, 1, 5, 15, 11, 9, 14, 3, 12, 13, 0},
            {0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15},
            {14, 10, 4, 8, 9, 15, 13, 6, 1, 12, 0, 2, 11, 7, 5, 3}
    };

    private final int digestLength;
    private final long[] h = new long[8];
    private final byte[] buffer = new byte[128];
    private int bufferPos = 0;
    private long t0 = 0L;
    private long t1 = 0L;

    public Blake2bDigest(int digestLength) {
        this(digestLength, null);
    }

    public Blake2bDigest(int digestLength, byte[] key) {
        if (digestLength < 1 || digestLength > 64) {
            throw new IllegalArgumentException("digestLength must be between 1 and 64");
        }
        int keyLen = key == null ? 0 : key.length;
        if (keyLen > 64) {
            throw new IllegalArgumentException("key length must be <= 64 bytes");
        }
        this.digestLength = digestLength;
        System.arraycopy(IV, 0, h, 0, 8);
        h[0] ^= 0x01010000L ^ ((long) keyLen << 8) ^ digestLength;
        if (keyLen > 0) {
            byte[] block = new byte[128];
            System.arraycopy(key, 0, block, 0, keyLen);
            update(block, 0, 128);
        }
    }

    public static byte[] hash512(byte[] data) {
        return hash(data, 64, null);
    }

    public static byte[] hash256(byte[] data) {
        return hash(data, 32, null);
    }

    public static String hash512Hex(String utf8) {
        return HexFormat.of().formatHex(hash512(Objects.requireNonNull(utf8).getBytes(StandardCharsets.UTF_8)));
    }

    public static byte[] hash(byte[] data, int digestLength, byte[] key) {
        Objects.requireNonNull(data, "data");
        Blake2bDigest d = new Blake2bDigest(digestLength, key);
        d.update(data, 0, data.length);
        return d.digest();
    }

    public void update(byte[] input, int offset, int length) {
        Objects.requireNonNull(input, "input");
        int pos = offset;
        int remaining = length;
        while (remaining > 0) {
            if (bufferPos == 128) {
                incrementCounter(128);
                compress(buffer, false);
                bufferPos = 0;
            }
            int toCopy = Math.min(128 - bufferPos, remaining);
            System.arraycopy(input, pos, buffer, bufferPos, toCopy);
            bufferPos += toCopy;
            pos += toCopy;
            remaining -= toCopy;
        }
    }

    public byte[] digest() {
        incrementCounter(bufferPos);
        Arrays.fill(buffer, bufferPos, 128, (byte) 0);
        compress(buffer, true);

        byte[] out = new byte[digestLength];
        for (int i = 0; i < digestLength; i++) {
            out[i] = (byte) (h[i >>> 3] >>> ((i & 7) << 3));
        }
        return out;
    }

    private void incrementCounter(int inc) {
        long prev = t0;
        t0 += inc;
        if (Long.compareUnsigned(t0, prev) < 0) {
            t1++;
        }
    }

    private void compress(byte[] block, boolean last) {
        long[] m = new long[16];
        for (int i = 0; i < 16; i++) {
            m[i] = littleEndianLong(block, i * 8);
        }

        long[] v = new long[16];
        System.arraycopy(h, 0, v, 0, 8);
        System.arraycopy(IV, 0, v, 8, 8);
        v[12] ^= t0;
        v[13] ^= t1;
        if (last) {
            v[14] = ~v[14];
        }

        for (int r = 0; r < 12; r++) {
            int[] s = SIGMA[r];
            mix(v, 0, 4, 8, 12, m[s[0]], m[s[1]]);
            mix(v, 1, 5, 9, 13, m[s[2]], m[s[3]]);
            mix(v, 2, 6, 10, 14, m[s[4]], m[s[5]]);
            mix(v, 3, 7, 11, 15, m[s[6]], m[s[7]]);
            mix(v, 0, 5, 10, 15, m[s[8]], m[s[9]]);
            mix(v, 1, 6, 11, 12, m[s[10]], m[s[11]]);
            mix(v, 2, 7, 8, 13, m[s[12]], m[s[13]]);
            mix(v, 3, 4, 9, 14, m[s[14]], m[s[15]]);
        }

        for (int i = 0; i < 8; i++) {
            h[i] ^= v[i] ^ v[i + 8];
        }
    }

    private static void mix(long[] v, int a, int b, int c, int d, long x, long y) {
        v[a] = v[a] + v[b] + x;
        v[d] = Long.rotateRight(v[d] ^ v[a], 32);
        v[c] = v[c] + v[d];
        v[b] = Long.rotateRight(v[b] ^ v[c], 24);
        v[a] = v[a] + v[b] + y;
        v[d] = Long.rotateRight(v[d] ^ v[a], 16);
        v[c] = v[c] + v[d];
        v[b] = Long.rotateRight(v[b] ^ v[c], 63);
    }

    private static long littleEndianLong(byte[] b, int off) {
        return ((long) b[off] & 0xFFL)
                | (((long) b[off + 1] & 0xFFL) << 8)
                | (((long) b[off + 2] & 0xFFL) << 16)
                | (((long) b[off + 3] & 0xFFL) << 24)
                | (((long) b[off + 4] & 0xFFL) << 32)
                | (((long) b[off + 5] & 0xFFL) << 40)
                | (((long) b[off + 6] & 0xFFL) << 48)
                | (((long) b[off + 7] & 0xFFL) << 56);
    }
}

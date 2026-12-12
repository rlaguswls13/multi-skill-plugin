package com.msp.prob.xorfilter;

import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;

/**
 * Static 8-bit or 16-bit Xor Filter for immutable set membership testing.
 *
 * <p>Built using 3-hash hypergraph peeling and reverse XOR fingerprint assignment
 * (Graf &amp; Lemire, 2020). Guarantees <strong>0% false negatives</strong> with an
 * expected false positive rate of {@code 1 / 256} (~0.39%) for 8-bit fingerprints
 * and {@code 1 / 65536} (~0.0015%) for 16-bit fingerprints, using ~1.23 bytes per key
 * (8-bit) or ~2.46 bytes per key (16-bit).
 *
 * <p>Instances are immutable and thread-safe for concurrent {@link #mightContain(String)} queries.
 */
public final class XorFilter {

    /**
     * Supported fingerprint widths for {@link XorFilter}.
     */
    public enum FingerprintBits {
        BITS_8(8, 0xFF),
        BITS_16(16, 0xFFFF);

        private final int bits;
        private final int mask;

        FingerprintBits(int bits, int mask) {
            this.bits = bits;
            this.mask = mask;
        }

        public int bits() {
            return bits;
        }

        int mask() {
            return mask;
        }
    }

    private static final int MAX_ATTEMPTS = 128;
    private static final long SEED_INCREMENT = 0x9E3779B97F4A7C15L;

    private final FingerprintBits fingerprintBits;
    private final int itemCount;
    private final int blockLength;
    private final long seed;
    private final byte[] fp8;
    private final short[] fp16;

    private XorFilter(
            FingerprintBits fingerprintBits,
            int itemCount,
            int blockLength,
            long seed,
            byte[] fp8,
            short[] fp16) {
        this.fingerprintBits = fingerprintBits;
        this.itemCount = itemCount;
        this.blockLength = blockLength;
        this.seed = seed;
        this.fp8 = fp8;
        this.fp16 = fp16;
    }

    /**
     * Builds an 8-bit Xor Filter (~0.39% FPR) from the given static key collection.
     *
     * @param keys non-null collection of non-null keys (duplicates are ignored)
     * @return an immutable {@link XorFilter}
     */
    public static XorFilter build(Collection<String> keys) {
        return build(keys, FingerprintBits.BITS_8);
    }

    /**
     * Builds an 8-bit Xor Filter (~0.39% FPR) from the given static key collection.
     */
    public static XorFilter build8(Collection<String> keys) {
        return build(keys, FingerprintBits.BITS_8);
    }

    /**
     * Builds a 16-bit Xor Filter (~0.0015% FPR) from the given static key collection.
     */
    public static XorFilter build16(Collection<String> keys) {
        return build(keys, FingerprintBits.BITS_16);
    }

    /**
     * Builds an Xor Filter with the specified fingerprint width from the given keys.
     *
     * @param keys            non-null collection of non-null keys
     * @param fingerprintBits 8-bit or 16-bit fingerprint width
     * @return an immutable {@link XorFilter}
     */
    public static XorFilter build(Collection<String> keys, FingerprintBits fingerprintBits) {
        Objects.requireNonNull(keys, "keys must not be null");
        Objects.requireNonNull(fingerprintBits, "fingerprintBits must not be null");

        Set<Long> uniqueHashes = new HashSet<>(Math.max(16, (int) (keys.size() / 0.75f) + 1));
        for (String key : keys) {
            Objects.requireNonNull(key, "keys must not contain null elements");
            uniqueHashes.add(hashString(key));
        }

        int n = uniqueHashes.size();
        if (n == 0) {
            return new XorFilter(fingerprintBits, 0, 0, 0L, new byte[0], new short[0]);
        }

        long[] rawHashes = new long[n];
        int idx = 0;
        for (Long h : uniqueHashes) {
            rawHashes[idx++] = h;
        }

        double factor = 1.23;
        long seed = 0x243F6A8885A308D3L;

        for (int attempt = 0; attempt < MAX_ATTEMPTS; attempt++) {
            if (attempt > 0 && attempt % 16 == 0) {
                factor += 0.05;
            }
            int capacity = (int) Math.floor(factor * n) + 32;
            int blockLength = Math.max(1, (capacity + 2) / 3);
            int totalSlots = blockLength * 3;

            XorFilter built = tryBuild(rawHashes, n, blockLength, totalSlots, seed, fingerprintBits);
            if (built != null) {
                return built;
            }
            seed = mix64(seed + SEED_INCREMENT);
        }

        throw new IllegalStateException("Failed to peel Xor Filter hypergraph after " + MAX_ATTEMPTS + " attempts");
    }

    private static XorFilter tryBuild(
            long[] rawHashes,
            int n,
            int blockLength,
            int totalSlots,
            long seed,
            FingerprintBits bits) {
        long[] xorMask = new long[totalSlots];
        int[] count = new int[totalSlots];

        for (int i = 0; i < n; i++) {
            long h = mix64(rawHashes[i] ^ seed);
            int h0 = hash0(h, blockLength);
            int h1 = hash1(h, blockLength);
            int h2 = hash2(h, blockLength);

            xorMask[h0] ^= h;
            count[h0]++;
            xorMask[h1] ^= h;
            count[h1]++;
            xorMask[h2] ^= h;
            count[h2]++;
        }

        int[] aloneQueue = new int[totalSlots];
        int qHead = 0;
        int qTail = 0;
        for (int s = 0; s < totalSlots; s++) {
            if (count[s] == 1) {
                aloneQueue[qTail++] = s;
            }
        }

        long[] stackHash = new long[n];
        int[] stackSlot = new int[n];
        int stackSize = 0;

        while (qHead < qTail) {
            int slot = aloneQueue[qHead++];
            if (count[slot] != 1) {
                continue;
            }
            long h = xorMask[slot];
            stackHash[stackSize] = h;
            stackSlot[stackSize] = slot;
            stackSize++;

            int h0 = hash0(h, blockLength);
            int h1 = hash1(h, blockLength);
            int h2 = hash2(h, blockLength);

            xorMask[h0] ^= h;
            if (--count[h0] == 1) {
                aloneQueue[qTail++] = h0;
            }
            xorMask[h1] ^= h;
            if (--count[h1] == 1) {
                aloneQueue[qTail++] = h1;
            }
            xorMask[h2] ^= h;
            if (--count[h2] == 1) {
                aloneQueue[qTail++] = h2;
            }
        }

        if (stackSize != n) {
            return null;
        }

        int mask = bits.mask();
        if (bits == FingerprintBits.BITS_8) {
            byte[] fp8 = new byte[totalSlots];
            for (int i = n - 1; i >= 0; i--) {
                long h = stackHash[i];
                int slot = stackSlot[i];
                int h0 = hash0(h, blockLength);
                int h1 = hash1(h, blockLength);
                int h2 = hash2(h, blockLength);
                int fp = fingerprint(h, mask);
                fp8[slot] = (byte) (fp ^ (fp8[h0] & 0xFF) ^ (fp8[h1] & 0xFF) ^ (fp8[h2] & 0xFF));
            }
            return new XorFilter(bits, n, blockLength, seed, fp8, null);
        } else {
            short[] fp16 = new short[totalSlots];
            for (int i = n - 1; i >= 0; i--) {
                long h = stackHash[i];
                int slot = stackSlot[i];
                int h0 = hash0(h, blockLength);
                int h1 = hash1(h, blockLength);
                int h2 = hash2(h, blockLength);
                int fp = fingerprint(h, mask);
                fp16[slot] = (short) (fp ^ (fp16[h0] & 0xFFFF) ^ (fp16[h1] & 0xFFFF) ^ (fp16[h2] & 0xFFFF));
            }
            return new XorFilter(bits, n, blockLength, seed, null, fp16);
        }
    }

    /**
     * Tests whether the given key might be present in the static set.
     *
     * <p>Always returns {@code true} for keys included at build time (0% false negatives).
     *
     * @param key non-null key to test
     * @return {@code true} if the key might be in the set; {@code false} if definitely absent
     */
    public boolean mightContain(String key) {
        Objects.requireNonNull(key, "key must not be null");
        if (blockLength == 0) {
            return false;
        }
        long h = mix64(hashString(key) ^ seed);
        int h0 = hash0(h, blockLength);
        int h1 = hash1(h, blockLength);
        int h2 = hash2(h, blockLength);
        int expected = fingerprint(h, fingerprintBits.mask());

        if (fingerprintBits == FingerprintBits.BITS_8) {
            int actual = (fp8[h0] & 0xFF) ^ (fp8[h1] & 0xFF) ^ (fp8[h2] & 0xFF);
            return actual == expected;
        } else {
            int actual = (fp16[h0] & 0xFFFF) ^ (fp16[h1] & 0xFFFF) ^ (fp16[h2] & 0xFFFF);
            return actual == expected;
        }
    }

    /**
     * Returns the number of distinct keys encoded in this filter.
     */
    public int itemCount() {
        return itemCount;
    }

    /**
     * Returns the total number of fingerprint slots (3 * blockLength).
     */
    public int slotCount() {
        return blockLength * 3;
    }

    /**
     * Returns the fingerprint width configuration (8-bit or 16-bit).
     */
    public FingerprintBits fingerprintBits() {
        return fingerprintBits;
    }

    /**
     * Returns the theoretical false positive probability ({@code 2^-8} or {@code 2^-16}).
     */
    public double estimatedFpr() {
        return itemCount == 0 ? 0.0 : 1.0 / (1 << fingerprintBits.bits());
    }

    /**
     * Returns the raw fingerprint array storage size in bytes.
     */
    public long memoryBytes() {
        if (blockLength == 0) {
            return 0L;
        }
        return fingerprintBits == FingerprintBits.BITS_8
                ? fp8.length
                : (long) fp16.length * 2L;
    }

    private static int hash0(long h, int blockLength) {
        return reduce((int) h, blockLength);
    }

    private static int hash1(long h, int blockLength) {
        return reduce((int) Long.rotateLeft(h, 21), blockLength) + blockLength;
    }

    private static int hash2(long h, int blockLength) {
        return reduce((int) Long.rotateLeft(h, 42), blockLength) + (blockLength << 1);
    }

    private static int reduce(int hash, int n) {
        return (int) (((hash & 0xFFFFFFFFL) * n) >>> 32);
    }

    private static int fingerprint(long h, int mask) {
        return (int) ((h ^ (h >>> 32)) & mask);
    }

    private static long hashString(String s) {
        byte[] bytes = s.getBytes(StandardCharsets.UTF_8);
        long h = 0x517CC1B727220A95L ^ (bytes.length * 0x9E3779B97F4A7C15L);
        int i = 0;
        int len = bytes.length;
        while (i + 8 <= len) {
            long k = ((bytes[i] & 0xFFL))
                    | ((bytes[i + 1] & 0xFFL) << 8)
                    | ((bytes[i + 2] & 0xFFL) << 16)
                    | ((bytes[i + 3] & 0xFFL) << 24)
                    | ((bytes[i + 4] & 0xFFL) << 32)
                    | ((bytes[i + 5] & 0xFFL) << 40)
                    | ((bytes[i + 6] & 0xFFL) << 48)
                    | ((bytes[i + 7] & 0xFFL) << 56);
            h = mix64(h ^ mix64(k));
            i += 8;
        }
        long tail = 0L;
        int shift = 0;
        while (i < len) {
            tail |= (bytes[i++] & 0xFFL) << shift;
            shift += 8;
        }
        if (shift > 0) {
            h = mix64(h ^ mix64(tail));
        }
        return mix64(h);
    }

    private static long mix64(long z) {
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }
}

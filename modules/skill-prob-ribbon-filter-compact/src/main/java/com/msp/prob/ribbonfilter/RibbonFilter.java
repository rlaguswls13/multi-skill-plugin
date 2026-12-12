package com.msp.prob.ribbonfilter;

import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;

/**
 * Compact static membership Ribbon Filter using a 64-bit banded linear system over GF(2)
 * with 8-bit fingerprints (Dillinger &amp; Walzer, 2021).
 *
 * <p>Solves a banded system {@code A * x = b (mod 2)} via on-the-fly banded Gaussian elimination
 * and back-substitution. Guarantees <strong>0% false negatives</strong> with an expected false
 * positive rate of {@code 1 / 256} (~0.39%) while achieving space overhead as low as ~1.08 bytes/key
 * (~8.6 bits/key), more compact than both Bloom (~11.5 bits/key) and Xor8 (~9.84 bits/key) filters.
 *
 * <p>Instances are immutable and thread-safe for concurrent {@link #mightContain(String)} queries.
 */
public final class RibbonFilter {

    /** Band width in columns (fits in a single 64-bit {@code long}). */
    public static final int BAND_WIDTH = 64;

    /** Default slot overhead factor (~1.08x keys + band padding). */
    public static final double DEFAULT_OVERHEAD_FACTOR = 1.08;

    private static final int MAX_ATTEMPTS = 128;
    private static final long COEFF_MIX = 0x9E3779B97F4A7C15L;
    private static final long FP_MIX = 0xBF58476D1CE4E5B9L;
    private static final long SEED_STEP = 0x517CC1B727220A95L;

    private final int itemCount;
    private final int numStarts;
    private final long seed;
    private final byte[] solution;

    private RibbonFilter(int itemCount, int numStarts, long seed, byte[] solution) {
        this.itemCount = itemCount;
        this.numStarts = numStarts;
        this.seed = seed;
        this.solution = solution;
    }

    /**
     * Builds a compact 8-bit Ribbon Filter using the default overhead factor ({@value #DEFAULT_OVERHEAD_FACTOR}).
     *
     * @param keys non-null collection of non-null keys (duplicates are ignored)
     * @return an immutable {@link RibbonFilter}
     */
    public static RibbonFilter build(Collection<String> keys) {
        return build(keys, DEFAULT_OVERHEAD_FACTOR);
    }

    /**
     * Builds a compact 8-bit Ribbon Filter with a custom slot overhead factor.
     *
     * @param keys           non-null collection of non-null keys
     * @param overheadFactor multiplier &ge; 1.02 controlling slot count vs. build success rate
     * @return an immutable {@link RibbonFilter}
     */
    public static RibbonFilter build(Collection<String> keys, double overheadFactor) {
        Objects.requireNonNull(keys, "keys must not be null");
        if (!Double.isFinite(overheadFactor) || overheadFactor < 1.02) {
            throw new IllegalArgumentException("overheadFactor must be finite and >= 1.02");
        }

        Set<Long> uniqueHashes = new HashSet<>(Math.max(16, (int) (keys.size() / 0.75f) + 1));
        for (String key : keys) {
            Objects.requireNonNull(key, "keys must not contain null elements");
            uniqueHashes.add(hashString(key));
        }

        int n = uniqueHashes.size();
        if (n == 0) {
            return new RibbonFilter(0, 0, 0L, new byte[0]);
        }

        long[] rawHashes = new long[n];
        int idx = 0;
        for (Long h : uniqueHashes) {
            rawHashes[idx++] = h;
        }

        double currentOverhead = overheadFactor;
        long seed = 0x6A09E667F3BCC908L;

        for (int attempt = 0; attempt < MAX_ATTEMPTS; attempt++) {
            if (attempt > 0 && attempt % 16 == 0) {
                currentOverhead += 0.04;
            }
            int numSlots = Math.max(BAND_WIDTH, (int) Math.ceil(n * currentOverhead) + BAND_WIDTH);
            int numStarts = numSlots - BAND_WIDTH + 1;

            byte[] solution = trySolve(rawHashes, numSlots, numStarts, seed);
            if (solution != null) {
                return new RibbonFilter(n, numStarts, seed, solution);
            }
            seed = mix64(seed + SEED_STEP);
        }

        throw new IllegalStateException("Failed to solve Ribbon Filter GF(2) system after " + MAX_ATTEMPTS + " attempts");
    }

    private static byte[] trySolve(long[] rawHashes, int numSlots, int numStarts, long seed) {
        long[] pivotCoeff = new long[numSlots];
        byte[] pivotResult = new byte[numSlots];

        // 1. On-the-fly banded Gaussian elimination over GF(2)
        for (long rawHash : rawHashes) {
            long h = mix64(rawHash ^ seed);
            int start = startIndex(h, numStarts);
            long coeff = bandCoeff(h);
            byte result = fingerprint(h);

            int s = start;
            long c = coeff;
            byte r = result;

            while (true) {
                int tz = Long.numberOfTrailingZeros(c);
                s += tz;
                c >>>= tz;

                long existing = pivotCoeff[s];
                if (existing == 0L) {
                    pivotCoeff[s] = c;
                    pivotResult[s] = r;
                    break;
                }

                c ^= existing;
                r = (byte) (r ^ pivotResult[s]);

                if (c == 0L) {
                    if (r == 0) {
                        // Linearly dependent but consistent equation — already satisfied
                        break;
                    }
                    // Inconsistent system — retry with a different seed
                    return null;
                }
            }
        }

        // 2. Back-substitution from right to left
        byte[] solution = new byte[numSlots];
        for (int i = numSlots - 1; i >= 0; i--) {
            long c = pivotCoeff[i];
            if (c == 0L) {
                continue;
            }
            byte acc = pivotResult[i];
            long rem = c >>> 1;
            while (rem != 0L) {
                int offset = Long.numberOfTrailingZeros(rem) + 1;
                acc ^= solution[i + offset];
                rem &= (rem - 1L);
            }
            solution[i] = acc;
        }
        return solution;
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
        if (solution.length == 0) {
            return false;
        }
        long h = mix64(hashString(key) ^ seed);
        int start = startIndex(h, numStarts);
        long coeff = bandCoeff(h);
        byte expected = fingerprint(h);

        byte acc = 0;
        long c = coeff;
        while (c != 0L) {
            int bit = Long.numberOfTrailingZeros(c);
            acc ^= solution[start + bit];
            c &= (c - 1L);
        }
        return acc == expected;
    }

    /**
     * Returns the number of distinct keys encoded in this filter.
     */
    public int itemCount() {
        return itemCount;
    }

    /**
     * Returns the total number of 8-bit solution slots.
     */
    public int slotCount() {
        return solution.length;
    }

    /**
     * Returns the raw solution array size in bytes.
     */
    public long memoryBytes() {
        return solution.length;
    }

    /**
     * Returns the average storage cost in bits per encoded key.
     */
    public double bitsPerKey() {
        return itemCount == 0 ? 0.0 : (solution.length * 8.0) / itemCount;
    }

    /**
     * Returns the theoretical false positive probability ({@code 1 / 256 ≈ 0.00390625}).
     */
    public double estimatedFpr() {
        return itemCount == 0 ? 0.0 : 1.0 / 256.0;
    }

    private static int startIndex(long h, int numStarts) {
        return (int) ((((h >>> 32) & 0xFFFFFFFFL) * numStarts) >>> 32);
    }

    private static long bandCoeff(long h) {
        return mix64(h ^ COEFF_MIX) | 1L;
    }

    private static byte fingerprint(long h) {
        return (byte) (mix64(h ^ FP_MIX) & 0xFFL);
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

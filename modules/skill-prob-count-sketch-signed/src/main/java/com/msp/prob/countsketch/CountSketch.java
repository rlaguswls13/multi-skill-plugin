package com.msp.prob.countsketch;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Objects;

/**
 * Unbiased Count-Sketch (Charikar, Chen, Farach-Colton, 2002) using signed ({@code +1}/{@code -1})
 * hashes and a median-of-rows point query estimator.
 *
 * <p>Unlike Count-Min Sketch (which only supports non-negative updates and overestimates),
 * Count-Sketch is <strong>unbiased</strong> ({@code E[estimate(x)] = trueCount(x)}), naturally
 * supports <strong>negative updates / deletions</strong>, supports exact linear merging across
 * distributed shards, and can estimate inner products between two streams.
 */
public final class CountSketch {

    private static final long DEFAULT_SEED = 0x243F6A8885A308D3L;
    private static final long ROW_SEED_STEP = 0x9E3779B97F4A7C15L;

    private final int width;
    private final int depth;
    private final long seed;
    private final long[] rowSeeds;
    private final long[][] table;

    private long updateCount;
    private long netDeltaSum;

    private CountSketch(int width, int depth, long seed) {
        this.width = width;
        this.depth = depth;
        this.seed = seed;
        this.rowSeeds = new long[depth];
        long s = seed;
        for (int r = 0; r < depth; r++) {
            s = mix64(s + ROW_SEED_STEP);
            this.rowSeeds[r] = s;
        }
        this.table = new long[depth][width];
    }

    /**
     * Creates a Count-Sketch with the specified table dimensions and default deterministic seed.
     *
     * @param width number of signed counters per row (&ge; 2)
     * @param depth number of independent hash rows (&ge; 1; odd values such as 5 or 7 are recommended)
     * @return a new empty {@link CountSketch}
     */
    public static CountSketch create(int width, int depth) {
        return create(width, depth, DEFAULT_SEED);
    }

    /**
     * Creates a Count-Sketch with the specified dimensions and explicit seed.
     */
    public static CountSketch create(int width, int depth, long seed) {
        if (width < 2) {
            throw new IllegalArgumentException("width must be >= 2");
        }
        if (depth < 1) {
            throw new IllegalArgumentException("depth must be >= 1");
        }
        return new CountSketch(width, depth, seed);
    }

    /**
     * Creates a Count-Sketch sized for L2 error parameter {@code epsilon} and failure probability {@code delta}.
     *
     * <p>Uses {@code width = ceil(1 / epsilon^2)} and {@code depth = odd(ceil(ln(1 / delta)))}.
     *
     * @param epsilon accuracy parameter in {@code (0.0, 1.0)}
     * @param delta   failure probability in {@code (0.0, 1.0)}
     * @return a new empty {@link CountSketch}
     */
    public static CountSketch withAccuracy(double epsilon, double delta) {
        return withAccuracy(epsilon, delta, DEFAULT_SEED);
    }

    /**
     * Creates a Count-Sketch sized for {@code epsilon} and {@code delta} with an explicit seed.
     */
    public static CountSketch withAccuracy(double epsilon, double delta, long seed) {
        if (!Double.isFinite(epsilon) || epsilon <= 0.0 || epsilon >= 1.0) {
            throw new IllegalArgumentException("epsilon must be in (0.0, 1.0)");
        }
        if (!Double.isFinite(delta) || delta <= 0.0 || delta >= 1.0) {
            throw new IllegalArgumentException("delta must be in (0.0, 1.0)");
        }
        long rawWidth = (long) Math.ceil(1.0 / (epsilon * epsilon));
        if (rawWidth > Integer.MAX_VALUE / 4) {
            throw new IllegalArgumentException("epsilon is too small; width exceeds memory limits");
        }
        int width = (int) Math.max(4L, rawWidth);
        int depth = (int) Math.max(3L, Math.ceil(Math.log(1.0 / delta)));
        if ((depth & 1) == 0) {
            depth++;
        }
        return new CountSketch(width, depth, seed);
    }

    /**
     * Increments the frequency of {@code key} by {@code +1}.
     */
    public void add(String key) {
        add(key, 1L);
    }

    /**
     * Updates the frequency of {@code key} by {@code delta} (positive, negative, or zero).
     *
     * @param key   non-null key
     * @param delta signed update amount (negative values represent decrements/deletions)
     */
    public void add(String key, long delta) {
        Objects.requireNonNull(key, "key must not be null");
        if (delta == 0L) {
            return;
        }
        long keyHash = hashString(key);
        for (int r = 0; r < depth; r++) {
            long h = mix64(keyHash ^ rowSeeds[r]);
            int col = columnIndex(h, width);
            long sign = ((h & 1L) == 0L) ? 1L : -1L;
            table[r][col] += sign * delta;
        }
        updateCount++;
        netDeltaSum += delta;
    }

    /**
     * Returns the unbiased median-of-rows point frequency estimate for {@code key}.
     *
     * @param key non-null key
     * @return signed point estimate (may be positive, zero, or negative)
     */
    public long estimate(String key) {
        Objects.requireNonNull(key, "key must not be null");
        long keyHash = hashString(key);
        long[] estimates = new long[depth];
        for (int r = 0; r < depth; r++) {
            long h = mix64(keyHash ^ rowSeeds[r]);
            int col = columnIndex(h, width);
            long sign = ((h & 1L) == 0L) ? 1L : -1L;
            estimates[r] = sign * table[r][col];
        }
        return median(estimates);
    }

    /**
     * Merges {@code other} into this sketch in place (linear addition of signed counters).
     *
     * @param other compatible sketch with identical {@code width}, {@code depth}, and {@code seed}
     */
    public void mergeInPlace(CountSketch other) {
        validateCompatible(other);
        for (int r = 0; r < depth; r++) {
            long[] dst = this.table[r];
            long[] src = other.table[r];
            for (int c = 0; c < width; c++) {
                dst[c] += src[c];
            }
        }
        this.updateCount += other.updateCount;
        this.netDeltaSum += other.netDeltaSum;
    }

    /**
     * Returns a new {@link CountSketch} representing the linear merge of this sketch and {@code other}.
     */
    public CountSketch merge(CountSketch other) {
        validateCompatible(other);
        CountSketch combined = new CountSketch(this.width, this.depth, this.seed);
        for (int r = 0; r < depth; r++) {
            for (int c = 0; c < width; c++) {
                combined.table[r][c] = this.table[r][c] + other.table[r][c];
            }
        }
        combined.updateCount = this.updateCount + other.updateCount;
        combined.netDeltaSum = this.netDeltaSum + other.netDeltaSum;
        return combined;
    }

    /**
     * Estimates the inner product {@code <a, b>} between two compatible sketches using the
     * median of per-row dot products.
     */
    public long innerProduct(CountSketch other) {
        validateCompatible(other);
        long[] rowDots = new long[depth];
        for (int r = 0; r < depth; r++) {
            long dot = 0L;
            long[] a = this.table[r];
            long[] b = other.table[r];
            for (int c = 0; c < width; c++) {
                dot += a[c] * b[c];
            }
            rowDots[r] = dot;
        }
        return median(rowDots);
    }

    /**
     * Resets all counters and statistics to zero.
     */
    public void clear() {
        for (long[] row : table) {
            Arrays.fill(row, 0L);
        }
        updateCount = 0L;
        netDeltaSum = 0L;
    }

    public int width() {
        return width;
    }

    public int depth() {
        return depth;
    }

    public long seed() {
        return seed;
    }

    public long updateCount() {
        return updateCount;
    }

    public long netDeltaSum() {
        return netDeltaSum;
    }

    private void validateCompatible(CountSketch other) {
        Objects.requireNonNull(other, "other must not be null");
        if (this.width != other.width || this.depth != other.depth || this.seed != other.seed) {
            throw new IllegalArgumentException(
                    "Incompatible CountSketch parameters: (width=" + this.width + ", depth=" + this.depth
                            + ", seed=" + this.seed + ") vs (width=" + other.width + ", depth=" + other.depth
                            + ", seed=" + other.seed + ")");
        }
    }

    private static long median(long[] values) {
        Arrays.sort(values);
        int mid = values.length >>> 1;
        if ((values.length & 1) == 1) {
            return values[mid];
        }
        long a = values[mid - 1];
        long b = values[mid];
        return (a & b) + ((a ^ b) >> 1);
    }

    private static int columnIndex(long h, int width) {
        return (int) ((((h >>> 32) & 0xFFFFFFFFL) * width) >>> 32);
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

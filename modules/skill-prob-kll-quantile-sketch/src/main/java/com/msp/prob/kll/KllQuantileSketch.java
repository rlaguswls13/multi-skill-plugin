package com.msp.prob.kll;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.SplittableRandom;
import java.util.random.RandomGenerator;

/**
 * Karnin-Lang-Liberty (KLL) streaming quantile sketch with theoretical rank-error bounds.
 *
 * <p>Uses a hierarchy of compactors with exponentially decaying capacities
 * ({@code c = 2/3}) from the top level down to level 0. Each compaction sorts an even number
 * of items at level {@code h} and promotes either the even- or odd-indexed half to level
 * {@code h + 1} (weight {@code 2^(h+1)}), achieving {@code O((1 / epsilon) * sqrt(log(1 / delta)))}
 * space complexity while preserving exact total weight.
 *
 * <p>Supports deterministic seeded {@link RandomGenerator} instances for reproducible tests.
 */
public final class KllQuantileSketch {

    public static final int DEFAULT_K = 200;
    public static final int MIN_K = 8;
    private static final int MIN_COMPACTOR_CAPACITY = 2;
    private static final double CAPACITY_DECAY = 2.0 / 3.0;

    private static final class DoubleBuffer {
        double[] data;
        int size;

        DoubleBuffer(int initialCapacity) {
            this.data = new double[Math.max(4, initialCapacity)];
            this.size = 0;
        }

        void add(double value) {
            if (size == data.length) {
                data = Arrays.copyOf(data, data.length * 2);
            }
            data[size++] = value;
        }

        void clear() {
            size = 0;
        }
    }

    private final int k;
    private final RandomGenerator rng;
    private final List<DoubleBuffer> compactors;
    private long count;
    private double min;
    private double max;

    public KllQuantileSketch(int k, RandomGenerator rng) {
        if (k < MIN_K) {
            throw new IllegalArgumentException("k must be >= " + MIN_K + ": " + k);
        }
        this.k = k;
        this.rng = Objects.requireNonNull(rng, "rng must not be null");
        this.compactors = new ArrayList<>();
        this.compactors.add(new DoubleBuffer(k));
        this.count = 0L;
        this.min = Double.POSITIVE_INFINITY;
        this.max = Double.NEGATIVE_INFINITY;
    }

    public static KllQuantileSketch create() {
        return new KllQuantileSketch(DEFAULT_K, new SplittableRandom());
    }

    public static KllQuantileSketch create(int k) {
        return new KllQuantileSketch(k, new SplittableRandom());
    }

    public static KllQuantileSketch create(int k, long seed) {
        return new KllQuantileSketch(k, new SplittableRandom(seed));
    }

    public static KllQuantileSketch create(int k, RandomGenerator rng) {
        return new KllQuantileSketch(k, rng);
    }

    /**
     * Inserts a finite numeric observation into the sketch.
     */
    public void update(double value) {
        if (!Double.isFinite(value)) {
            throw new IllegalArgumentException("value must be finite: " + value);
        }
        if (count == 0L) {
            min = value;
            max = value;
        } else {
            if (value < min) {
                min = value;
            }
            if (value > max) {
                max = value;
            }
        }
        count++;
        compactors.get(0).add(value);
        if (compactors.get(0).size >= capacityAt(0, compactors.size())) {
            compress();
        }
    }

    /**
     * Inserts all finite values into the sketch.
     */
    public void updateAll(double... values) {
        Objects.requireNonNull(values, "values must not be null");
        for (double v : values) {
            update(v);
        }
    }

    /**
     * Estimates the value at normalized quantile {@code q} in {@code [0.0, 1.0]}.
     * Returns {@link Double#NaN} if the sketch is empty.
     */
    public double quantile(double q) {
        validateQuantile(q);
        if (count == 0L) {
            return Double.NaN;
        }
        if (q == 0.0) {
            return min;
        }
        if (q == 1.0) {
            return max;
        }
        WeightedView view = buildWeightedView();
        return view.quantile(q, min, max);
    }

    /**
     * Batch-estimates multiple quantiles in a single pass over the sorted weighted view.
     */
    public double[] quantiles(double... qs) {
        Objects.requireNonNull(qs, "qs must not be null");
        for (double q : qs) {
            validateQuantile(q);
        }
        double[] result = new double[qs.length];
        if (count == 0L) {
            Arrays.fill(result, Double.NaN);
            return result;
        }
        WeightedView view = buildWeightedView();
        for (int i = 0; i < qs.length; i++) {
            double q = qs[i];
            if (q == 0.0) {
                result[i] = min;
            } else if (q == 1.0) {
                result[i] = max;
            } else {
                result[i] = view.quantile(q, min, max);
            }
        }
        return result;
    }

    /**
     * Estimates the normalized rank (fraction of items {@code <= value}) in {@code [0.0, 1.0]}.
     * Returns {@link Double#NaN} if the sketch is empty.
     */
    public double rank(double value) {
        if (!Double.isFinite(value)) {
            throw new IllegalArgumentException("value must be finite: " + value);
        }
        if (count == 0L) {
            return Double.NaN;
        }
        if (value < min) {
            return 0.0;
        }
        if (value >= max) {
            return 1.0;
        }
        long leWeight = 0L;
        for (int h = 0; h < compactors.size(); h++) {
            DoubleBuffer buf = compactors.get(h);
            long weight = 1L << h;
            for (int i = 0; i < buf.size; i++) {
                if (buf.data[i] <= value) {
                    leWeight += weight;
                }
            }
        }
        return Math.min(1.0, (double) leWeight / (double) count);
    }

    /**
     * Estimates the Cumulative Distribution Function (CDF) at each split point.
     * Split points must be finite and strictly increasing.
     */
    public double[] cdf(double... splitPoints) {
        Objects.requireNonNull(splitPoints, "splitPoints must not be null");
        for (int i = 0; i < splitPoints.length; i++) {
            if (!Double.isFinite(splitPoints[i])) {
                throw new IllegalArgumentException("splitPoint must be finite: " + splitPoints[i]);
            }
            if (i > 0 && splitPoints[i] <= splitPoints[i - 1]) {
                throw new IllegalArgumentException("splitPoints must be strictly increasing");
            }
        }
        double[] result = new double[splitPoints.length];
        if (count == 0L) {
            Arrays.fill(result, Double.NaN);
            return result;
        }
        WeightedView view = buildWeightedView();
        for (int i = 0; i < splitPoints.length; i++) {
            result[i] = view.rank(splitPoints[i]);
        }
        return result;
    }

    /**
     * Merges {@code other} into this sketch in place.
     */
    public void merge(KllQuantileSketch other) {
        Objects.requireNonNull(other, "other must not be null");
        if (other.count == 0L) {
            return;
        }
        if (this.count == 0L) {
            this.min = other.min;
            this.max = other.max;
        } else {
            this.min = Math.min(this.min, other.min);
            this.max = Math.max(this.max, other.max);
        }
        this.count = Math.addExact(this.count, other.count);

        while (this.compactors.size() < other.compactors.size()) {
            this.compactors.add(new DoubleBuffer(MIN_COMPACTOR_CAPACITY));
        }
        for (int h = 0; h < other.compactors.size(); h++) {
            DoubleBuffer src = other.compactors.get(h);
            DoubleBuffer dst = this.compactors.get(h);
            for (int i = 0; i < src.size; i++) {
                dst.add(src.data[i]);
            }
        }
        compress();
    }

    /**
     * Combines two KLL sketches into a new merged sketch using {@code seed} for any compactions.
     */
    public static KllQuantileSketch combine(
            KllQuantileSketch first, KllQuantileSketch second, long seed) {
        Objects.requireNonNull(first, "first must not be null");
        Objects.requireNonNull(second, "second must not be null");
        int mergedK = Math.min(first.k, second.k);
        KllQuantileSketch merged = new KllQuantileSketch(mergedK, new SplittableRandom(seed));
        merged.merge(first);
        merged.merge(second);
        return merged;
    }

    /**
     * Combines two KLL sketches into a new merged sketch.
     */
    public static KllQuantileSketch combine(KllQuantileSketch first, KllQuantileSketch second) {
        return combine(first, second, 0x9E3779B97F4A7C15L);
    }

    public int k() {
        return k;
    }

    public long count() {
        return count;
    }

    public boolean isEmpty() {
        return count == 0L;
    }

    public double min() {
        return count == 0L ? Double.NaN : min;
    }

    public double max() {
        return count == 0L ? Double.NaN : max;
    }

    public int numLevels() {
        return compactors.size();
    }

    public int retainedItems() {
        int sum = 0;
        for (DoubleBuffer buf : compactors) {
            sum += buf.size;
        }
        return sum;
    }

    /**
     * Approximate upper bound on normalized rank error (~1.65 / k^0.93 for standard KLL).
     */
    public double normalizedRankError() {
        return Math.min(1.0, 2.5 / k);
    }

    private int capacityAt(int level, int totalLevels) {
        int depthFromTop = (totalLevels - 1) - level;
        int cap = (int) Math.ceil(k * Math.pow(CAPACITY_DECAY, depthFromTop));
        return Math.max(MIN_COMPACTOR_CAPACITY, cap);
    }

    private void compress() {
        boolean compacted;
        do {
            compacted = false;
            for (int h = 0; h < compactors.size(); h++) {
                int cap = capacityAt(h, compactors.size());
                DoubleBuffer current = compactors.get(h);
                if (current.size >= cap && current.size >= 2) {
                    if (h == compactors.size() - 1) {
                        compactors.add(new DoubleBuffer(k));
                    }
                    compactLevel(h);
                    compacted = true;
                }
            }
        } while (compacted);
    }

    private void compactLevel(int level) {
        DoubleBuffer current = compactors.get(level);
        DoubleBuffer next = compactors.get(level + 1);

        int n = current.size;
        boolean odd = (n & 1) == 1;
        double leftover = odd ? current.data[n - 1] : 0.0;
        int evenLen = odd ? n - 1 : n;

        Arrays.sort(current.data, 0, evenLen);
        int offset = rng.nextBoolean() ? 1 : 0;
        for (int i = offset; i < evenLen; i += 2) {
            next.add(current.data[i]);
        }

        current.clear();
        if (odd) {
            current.add(leftover);
        }
    }

    private WeightedView buildWeightedView() {
        int total = retainedItems();
        double[] values = new double[total];
        long[] weights = new long[total];
        Integer[] order = new Integer[total];

        int idx = 0;
        for (int h = 0; h < compactors.size(); h++) {
            DoubleBuffer buf = compactors.get(h);
            long weight = 1L << h;
            for (int i = 0; i < buf.size; i++) {
                values[idx] = buf.data[i];
                weights[idx] = weight;
                order[idx] = idx;
                idx++;
            }
        }

        Arrays.sort(order, (a, b) -> Double.compare(values[a], values[b]));

        double[] sortedValues = new double[total];
        long[] cumulativeWeights = new long[total];
        long running = 0L;
        for (int i = 0; i < total; i++) {
            int src = order[i];
            sortedValues[i] = values[src];
            running += weights[src];
            cumulativeWeights[i] = running;
        }
        return new WeightedView(sortedValues, cumulativeWeights, running);
    }

    private static void validateQuantile(double q) {
        if (!Double.isFinite(q) || q < 0.0 || q > 1.0) {
            throw new IllegalArgumentException("quantile must be in [0.0, 1.0]: " + q);
        }
    }

    private record WeightedView(double[] sortedValues, long[] cumulativeWeights, long totalWeight) {

        double quantile(double q, double min, double max) {
            long target = (long) Math.ceil(q * totalWeight);
            if (target <= 0L) {
                return min;
            }
            if (target >= totalWeight) {
                return max;
            }
            int lo = 0;
            int hi = cumulativeWeights.length - 1;
            while (lo < hi) {
                int mid = (lo + hi) >>> 1;
                if (cumulativeWeights[mid] < target) {
                    lo = mid + 1;
                } else {
                    hi = mid;
                }
            }
            return sortedValues[lo];
        }

        double rank(double splitPoint) {
            int lo = 0;
            int hi = sortedValues.length;
            while (lo < hi) {
                int mid = (lo + hi) >>> 1;
                if (sortedValues[mid] <= splitPoint) {
                    lo = mid + 1;
                } else {
                    hi = mid;
                }
            }
            if (lo == 0) {
                return 0.0;
            }
            return (double) cumulativeWeights[lo - 1] / (double) totalWeight;
        }
    }
}

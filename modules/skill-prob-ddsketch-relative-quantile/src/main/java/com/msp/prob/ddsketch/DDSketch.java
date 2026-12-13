package com.msp.prob.ddsketch;

import java.util.Arrays;
import java.util.Objects;

/**
 * Datadog DDSketch (Masson, Rim, Lee 2019) relative-error-guaranteed quantile sketch.
 *
 * <p>Maps values logarithmically into buckets of base {@code gamma = (1 + alpha) / (1 - alpha)},
 * guaranteeing that any estimated quantile {@code q} is within relative error {@code alpha}
 * ({@code |estimated - true| <= alpha * true}) across arbitrary dynamic ranges (e.g., microseconds
 * to hours), while bounding memory via a lowest-collapsing dense bin store that preserves tail
 * quantile accuracy ({@code p95}, {@code p99}, {@code p999}).
 *
 * <p>Supports positive, zero, and negative finite values, exact {@code count/sum/min/max}, and
 * associative {@code mergeWith}/{@code combine}.
 */
public final class DDSketch {

    public static final int DEFAULT_MAX_BINS = 2048;
    public static final double DEFAULT_ZERO_THRESHOLD = 1e-9;
    private static final int MIN_MAX_BINS = 16;

    private final double relativeAccuracy;
    private final double gamma;
    private final double logGamma;
    private final double multiplier;
    private final double zeroThreshold;
    private final int maxBins;

    private final CollapsibleDenseStore positiveStore;
    private final CollapsibleDenseStore negativeStore;
    private long zeroCount;
    private long count;
    private double sum;
    private double min;
    private double max;

    public DDSketch(double relativeAccuracy, int maxBins, double zeroThreshold) {
        if (!Double.isFinite(relativeAccuracy) || relativeAccuracy <= 0.0 || relativeAccuracy >= 1.0) {
            throw new IllegalArgumentException(
                    "relativeAccuracy must be in (0.0, 1.0): " + relativeAccuracy);
        }
        if (maxBins < MIN_MAX_BINS) {
            throw new IllegalArgumentException("maxBins must be >= " + MIN_MAX_BINS + ": " + maxBins);
        }
        if (!Double.isFinite(zeroThreshold) || zeroThreshold < 0.0) {
            throw new IllegalArgumentException("zeroThreshold must be >= 0: " + zeroThreshold);
        }
        this.relativeAccuracy = relativeAccuracy;
        this.gamma = (1.0 + relativeAccuracy) / (1.0 - relativeAccuracy);
        this.logGamma = Math.log(gamma);
        this.multiplier = 1.0 / logGamma;
        this.zeroThreshold = zeroThreshold;
        this.maxBins = maxBins;
        this.positiveStore = new CollapsibleDenseStore(maxBins);
        this.negativeStore = new CollapsibleDenseStore(maxBins);
        this.zeroCount = 0L;
        this.count = 0L;
        this.sum = 0.0;
        this.min = Double.POSITIVE_INFINITY;
        this.max = Double.NEGATIVE_INFINITY;
    }

    public static DDSketch create(double relativeAccuracy) {
        return new DDSketch(relativeAccuracy, DEFAULT_MAX_BINS, DEFAULT_ZERO_THRESHOLD);
    }

    public static DDSketch create(double relativeAccuracy, int maxBins) {
        return new DDSketch(relativeAccuracy, maxBins, DEFAULT_ZERO_THRESHOLD);
    }

    /**
     * Records a single finite observation.
     */
    public void accept(double value) {
        accept(value, 1L);
    }

    /**
     * Records {@code weight} occurrences of a finite observation.
     */
    public void accept(double value, long weight) {
        if (!Double.isFinite(value)) {
            throw new IllegalArgumentException("value must be finite: " + value);
        }
        if (weight <= 0L) {
            throw new IllegalArgumentException("weight must be >= 1: " + weight);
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
        count = Math.addExact(count, weight);
        sum += value * weight;

        if (value > zeroThreshold) {
            positiveStore.add(indexOf(value), weight);
        } else if (value < -zeroThreshold) {
            negativeStore.add(indexOf(-value), weight);
        } else {
            zeroCount = Math.addExact(zeroCount, weight);
        }
    }

    /**
     * Estimates the value at quantile {@code q} in {@code [0.0, 1.0]}.
     * Returns {@link Double#NaN} if the sketch is empty.
     */
    public double quantile(double q) {
        if (!Double.isFinite(q) || q < 0.0 || q > 1.0) {
            throw new IllegalArgumentException("quantile must be in [0.0, 1.0]: " + q);
        }
        if (count == 0L) {
            return Double.NaN;
        }
        if (q == 0.0) {
            return min;
        }
        if (q == 1.0) {
            return max;
        }

        double rank = q * (count - 1);
        long negTotal = negativeStore.totalCount();

        double estimate;
        if (rank < negTotal) {
            // Negative store is ordered by magnitude; reverse rank for signed ascending order.
            double reversedRank = (negTotal - 1) - rank;
            int key = negativeStore.keyAtRank(reversedRank);
            estimate = -valueOf(key);
        } else if (rank < negTotal + zeroCount) {
            estimate = 0.0;
        } else {
            double posRank = rank - negTotal - zeroCount;
            int key = positiveStore.keyAtRank(posRank);
            estimate = valueOf(key);
        }

        return Math.max(min, Math.min(max, estimate));
    }

    /**
     * Computes multiple quantiles.
     */
    public double[] quantiles(double... qs) {
        Objects.requireNonNull(qs, "qs must not be null");
        double[] out = new double[qs.length];
        for (int i = 0; i < qs.length; i++) {
            out[i] = quantile(qs[i]);
        }
        return out;
    }

    /**
     * Merges {@code other} into this sketch in place. Both sketches must share the same
     * {@code relativeAccuracy} and {@code zeroThreshold}.
     */
    public void mergeWith(DDSketch other) {
        Objects.requireNonNull(other, "other must not be null");
        if (Double.compare(this.relativeAccuracy, other.relativeAccuracy) != 0
                || Double.compare(this.zeroThreshold, other.zeroThreshold) != 0) {
            throw new IllegalArgumentException(
                    "Cannot merge DDSketches with different parameters: alpha="
                            + this.relativeAccuracy + " vs " + other.relativeAccuracy);
        }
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
        this.sum += other.sum;
        this.zeroCount = Math.addExact(this.zeroCount, other.zeroCount);
        this.positiveStore.mergeWith(other.positiveStore);
        this.negativeStore.mergeWith(other.negativeStore);
    }

    /**
     * Combines two compatible DDSketches into a new merged sketch.
     */
    public static DDSketch combine(DDSketch first, DDSketch second) {
        Objects.requireNonNull(first, "first must not be null");
        Objects.requireNonNull(second, "second must not be null");
        int mergedMaxBins = Math.max(first.maxBins, second.maxBins);
        DDSketch merged = new DDSketch(first.relativeAccuracy, mergedMaxBins, first.zeroThreshold);
        merged.mergeWith(first);
        merged.mergeWith(second);
        return merged;
    }

    public double relativeAccuracy() {
        return relativeAccuracy;
    }

    public int maxBins() {
        return maxBins;
    }

    public long count() {
        return count;
    }

    public boolean isEmpty() {
        return count == 0L;
    }

    public double sum() {
        return sum;
    }

    public double average() {
        return count == 0L ? Double.NaN : sum / count;
    }

    public double min() {
        return count == 0L ? Double.NaN : min;
    }

    public double max() {
        return count == 0L ? Double.NaN : max;
    }

    public int binCount() {
        return positiveStore.allocatedBins() + negativeStore.allocatedBins() + (zeroCount > 0 ? 1 : 0);
    }

    private int indexOf(double positiveValue) {
        return (int) Math.ceil(Math.log(positiveValue) * multiplier);
    }

    private double valueOf(int key) {
        return 2.0 * Math.exp(key * logGamma) / (1.0 + gamma);
    }

    /**
     * Lowest-collapsing dense bin store bounding memory to at most {@code maxBins} longs.
     */
    private static final class CollapsibleDenseStore {
        private final int maxBins;
        private long[] bins;
        private int offset;
        private int minKey;
        private int maxKey;
        private long totalCount;

        CollapsibleDenseStore(int maxBins) {
            this.maxBins = maxBins;
            this.bins = new long[0];
            this.offset = 0;
            this.minKey = Integer.MAX_VALUE;
            this.maxKey = Integer.MIN_VALUE;
            this.totalCount = 0L;
        }

        void add(int key, long weight) {
            if (totalCount == 0L) {
                bins = new long[1];
                offset = key;
                minKey = key;
                maxKey = key;
                bins[0] = weight;
                totalCount = weight;
                return;
            }

            if (key < offset) {
                long span = (long) maxKey - (long) key + 1L;
                if (span <= maxBins) {
                    int newLen = (int) span;
                    int shift = offset - key;
                    long[] next = new long[newLen];
                    System.arraycopy(bins, 0, next, shift, bins.length);
                    bins = next;
                    offset = key;
                    minKey = key;
                    bins[0] = Math.addExact(bins[0], weight);
                } else {
                    int newOffset = maxKey - maxBins + 1;
                    if (newOffset < offset) {
                        int shift = offset - newOffset;
                        long[] next = new long[maxBins];
                        System.arraycopy(bins, 0, next, shift, Math.min(bins.length, maxBins - shift));
                        bins = next;
                        offset = newOffset;
                    }
                    minKey = offset;
                    bins[0] = Math.addExact(bins[0], weight);
                }
            } else if (key >= offset + bins.length) {
                long span = (long) key - (long) offset + 1L;
                if (span <= maxBins) {
                    bins = Arrays.copyOf(bins, (int) span);
                    maxKey = key;
                    bins[key - offset] = Math.addExact(bins[key - offset], weight);
                } else {
                    int newOffset = key - maxBins + 1;
                    int shift = newOffset - offset;
                    long collapsed = 0L;
                    int collapseEnd = Math.min(shift, bins.length);
                    for (int i = 0; i < collapseEnd; i++) {
                        collapsed = Math.addExact(collapsed, bins[i]);
                    }
                    long[] next = new long[maxBins];
                    if (shift < bins.length) {
                        System.arraycopy(bins, shift, next, 0, bins.length - shift);
                    }
                    next[0] = Math.addExact(next[0], collapsed);
                    bins = next;
                    offset = newOffset;
                    minKey = Math.max(minKey, newOffset);
                    maxKey = key;
                    bins[key - offset] = Math.addExact(bins[key - offset], weight);
                }
            } else {
                int idx = key - offset;
                bins[idx] = Math.addExact(bins[idx], weight);
                if (key < minKey) {
                    minKey = key;
                }
                if (key > maxKey) {
                    maxKey = key;
                }
            }

            totalCount = Math.addExact(totalCount, weight);
        }

        void mergeWith(CollapsibleDenseStore other) {
            if (other.totalCount == 0L) {
                return;
            }
            for (int i = 0; i < other.bins.length; i++) {
                long c = other.bins[i];
                if (c > 0L) {
                    add(other.offset + i, c);
                }
            }
        }

        int keyAtRank(double rank) {
            long cumulative = 0L;
            for (int i = 0; i < bins.length; i++) {
                cumulative += bins[i];
                if (cumulative > rank) {
                    return offset + i;
                }
            }
            return maxKey;
        }

        long totalCount() {
            return totalCount;
        }

        int allocatedBins() {
            return bins.length;
        }
    }
}

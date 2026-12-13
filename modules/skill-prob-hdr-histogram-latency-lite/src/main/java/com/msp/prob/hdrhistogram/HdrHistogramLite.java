package com.msp.prob.hdrhistogram;

import java.util.Arrays;
import java.util.Objects;

/**
 * Lightweight High Dynamic Range (HDR) integer latency histogram (inspired by Gil Tene's HdrHistogram).
 *
 * <p>Uses power-of-two logarithmic buckets with linear sub-buckets to maintain configurable
 * significant value digits ({@code 1..5}) across a wide dynamic range (e.g., 1 microsecond to
 * 1 hour) in constant {@code O(1)} recording time with zero allocations on the hot path.
 *
 * <p>Supports {@code p50/p90/p95/p99/p999} and arbitrary {@code valueAtPercentile(p)},
 * {@code mean()}, {@code stdDev()}, exact {@code minValue()}/{@code maxValue()}, {@code merge()},
 * and {@code reset()}.
 */
public final class HdrHistogramLite {

    public static final int MIN_SIGNIFICANT_DIGITS = 1;
    public static final int MAX_SIGNIFICANT_DIGITS = 5;
    public static final int DEFAULT_SIGNIFICANT_DIGITS = 3;

    private final long highestTrackableValue;
    private final int significantDigits;
    private final int subBucketCountMagnitude;
    private final int subBucketHalfCountMagnitude;
    private final int subBucketCount;
    private final int subBucketHalfCount;
    private final long subBucketMask;
    private final int bucketCount;
    private final long[] counts;

    private long totalCount;
    private long minValue;
    private long maxValue;

    public HdrHistogramLite(long highestTrackableValue, int significantDigits) {
        if (highestTrackableValue < 2L) {
            throw new IllegalArgumentException(
                    "highestTrackableValue must be >= 2: " + highestTrackableValue);
        }
        if (significantDigits < MIN_SIGNIFICANT_DIGITS || significantDigits > MAX_SIGNIFICANT_DIGITS) {
            throw new IllegalArgumentException(
                    "significantDigits must be in [1, 5]: " + significantDigits);
        }
        this.highestTrackableValue = highestTrackableValue;
        this.significantDigits = significantDigits;

        long largestValueWithSingleUnitResolution = 2L * (long) Math.pow(10, significantDigits);
        this.subBucketCountMagnitude =
                (int) Math.ceil(Math.log(largestValueWithSingleUnitResolution) / Math.log(2.0));
        this.subBucketHalfCountMagnitude = subBucketCountMagnitude - 1;
        this.subBucketCount = 1 << subBucketCountMagnitude;
        this.subBucketHalfCount = subBucketCount >>> 1;
        this.subBucketMask = subBucketCount - 1L;

        long smallestUntrackableValue = subBucketCount;
        int buckets = 1;
        while (smallestUntrackableValue <= highestTrackableValue
                && smallestUntrackableValue > 0L
                && buckets < 62) {
            smallestUntrackableValue <<= 1;
            buckets++;
        }
        this.bucketCount = buckets;
        int arrayLen = (bucketCount + 1) * subBucketHalfCount;
        this.counts = new long[arrayLen];
        this.totalCount = 0L;
        this.minValue = Long.MAX_VALUE;
        this.maxValue = 0L;
    }

    public static HdrHistogramLite create(long highestTrackableValue, int significantDigits) {
        return new HdrHistogramLite(highestTrackableValue, significantDigits);
    }

    public static HdrHistogramLite create(long highestTrackableValue) {
        return new HdrHistogramLite(highestTrackableValue, DEFAULT_SIGNIFICANT_DIGITS);
    }

    /**
     * Convenience factory for microsecond latency tracking up to {@code maxSeconds} seconds.
     */
    public static HdrHistogramLite microseconds(long maxSeconds, int significantDigits) {
        if (maxSeconds <= 0L) {
            throw new IllegalArgumentException("maxSeconds must be >= 1: " + maxSeconds);
        }
        return new HdrHistogramLite(Math.multiplyExact(maxSeconds, 1_000_000L), significantDigits);
    }

    /**
     * Records a single non-negative latency sample in {@code [0, highestTrackableValue]}.
     */
    public void recordValue(long value) {
        recordValueWithCount(value, 1L);
    }

    /**
     * Records {@code count} occurrences of {@code value}.
     */
    public void recordValueWithCount(long value, long count) {
        if (value < 0L || value > highestTrackableValue) {
            throw new IllegalArgumentException(
                    "value " + value + " out of trackable range [0, " + highestTrackableValue + "]");
        }
        if (count <= 0L) {
            throw new IllegalArgumentException("count must be >= 1: " + count);
        }
        int idx = countsArrayIndex(value);
        counts[idx] = Math.addExact(counts[idx], count);
        totalCount = Math.addExact(totalCount, count);
        if (value < minValue) {
            minValue = value;
        }
        if (value > maxValue) {
            maxValue = value;
        }
    }

    /**
     * Returns the latency value at the given {@code percentile} in {@code [0.0, 100.0]}.
     * Returns {@code 0L} when no samples have been recorded.
     */
    public long valueAtPercentile(double percentile) {
        if (!Double.isFinite(percentile) || percentile < 0.0 || percentile > 100.0) {
            throw new IllegalArgumentException("percentile must be in [0.0, 100.0]: " + percentile);
        }
        if (totalCount == 0L) {
            return 0L;
        }
        if (percentile == 0.0) {
            return minValue;
        }
        long targetCount = Math.max(1L, (long) Math.ceil((percentile / 100.0) * totalCount));
        long running = 0L;
        for (int i = 0; i < counts.length; i++) {
            long c = counts[i];
            if (c > 0L) {
                running += c;
                if (running >= targetCount) {
                    long val = highestEquivalentValueFromIndex(i);
                    return Math.min(val, maxValue);
                }
            }
        }
        return maxValue;
    }

    public long p50() {
        return valueAtPercentile(50.0);
    }

    public long p90() {
        return valueAtPercentile(90.0);
    }

    public long p95() {
        return valueAtPercentile(95.0);
    }

    public long p99() {
        return valueAtPercentile(99.0);
    }

    public long p999() {
        return valueAtPercentile(99.9);
    }

    /**
     * Computes the approximate arithmetic mean across recorded buckets.
     * Returns {@code 0.0} if empty.
     */
    public double mean() {
        if (totalCount == 0L) {
            return 0.0;
        }
        double weightedSum = 0.0;
        for (int i = 0; i < counts.length; i++) {
            long c = counts[i];
            if (c > 0L) {
                weightedSum += medianEquivalentValueFromIndex(i) * (double) c;
            }
        }
        return weightedSum / totalCount;
    }

    /**
     * Computes the approximate population standard deviation across recorded buckets.
     * Returns {@code 0.0} if empty.
     */
    public double stdDev() {
        if (totalCount == 0L) {
            return 0.0;
        }
        double mean = mean();
        double varianceSum = 0.0;
        for (int i = 0; i < counts.length; i++) {
            long c = counts[i];
            if (c > 0L) {
                double diff = medianEquivalentValueFromIndex(i) - mean;
                varianceSum += diff * diff * (double) c;
            }
        }
        return Math.sqrt(Math.max(0.0, varianceSum / totalCount));
    }

    /**
     * Merges {@code other} into this histogram in place. Both histograms must have matching
     * {@code highestTrackableValue} and {@code significantDigits}.
     */
    public void merge(HdrHistogramLite other) {
        Objects.requireNonNull(other, "other must not be null");
        if (this.highestTrackableValue != other.highestTrackableValue
                || this.significantDigits != other.significantDigits) {
            throw new IllegalArgumentException(
                    "Cannot merge histograms with different configurations: ("
                            + this.highestTrackableValue + ", " + this.significantDigits + ") vs ("
                            + other.highestTrackableValue + ", " + other.significantDigits + ")");
        }
        if (other.totalCount == 0L) {
            return;
        }
        for (int i = 0; i < counts.length; i++) {
            if (other.counts[i] > 0L) {
                counts[i] = Math.addExact(counts[i], other.counts[i]);
            }
        }
        if (this.totalCount == 0L) {
            this.minValue = other.minValue;
            this.maxValue = other.maxValue;
        } else {
            this.minValue = Math.min(this.minValue, other.minValue);
            this.maxValue = Math.max(this.maxValue, other.maxValue);
        }
        this.totalCount = Math.addExact(this.totalCount, other.totalCount);
    }

    /**
     * Combines two compatible histograms into a new merged histogram.
     */
    public static HdrHistogramLite combine(HdrHistogramLite first, HdrHistogramLite second) {
        Objects.requireNonNull(first, "first must not be null");
        Objects.requireNonNull(second, "second must not be null");
        HdrHistogramLite merged = new HdrHistogramLite(first.highestTrackableValue, first.significantDigits);
        merged.merge(first);
        merged.merge(second);
        return merged;
    }

    /**
     * Resets all bucket counts and summary statistics to zero.
     */
    public void reset() {
        Arrays.fill(counts, 0L);
        totalCount = 0L;
        minValue = Long.MAX_VALUE;
        maxValue = 0L;
    }

    public long totalCount() {
        return totalCount;
    }

    public boolean isEmpty() {
        return totalCount == 0L;
    }

    public long minValue() {
        return totalCount == 0L ? 0L : minValue;
    }

    public long maxValue() {
        return totalCount == 0L ? 0L : maxValue;
    }

    public long highestTrackableValue() {
        return highestTrackableValue;
    }

    public int significantDigits() {
        return significantDigits;
    }

    public int bucketArrayLength() {
        return counts.length;
    }

    private int countsArrayIndex(long value) {
        int leadingZeros = Long.numberOfLeadingZeros(value | subBucketMask);
        int bucketIndex = (64 - subBucketCountMagnitude) - leadingZeros;
        int subBucketIndex = (int) (value >>> bucketIndex);
        int bucketBaseIndex = (bucketIndex + 1) << subBucketHalfCountMagnitude;
        int offsetInBucket = subBucketIndex - subBucketHalfCount;
        return bucketBaseIndex + offsetInBucket;
    }

    private long lowestEquivalentValueFromIndex(int index) {
        if (index < subBucketCount) {
            return index;
        }
        int bucketIndex = (index >>> subBucketHalfCountMagnitude) - 1;
        int subBucketIndex = (index & (subBucketHalfCount - 1)) + subBucketHalfCount;
        return ((long) subBucketIndex) << bucketIndex;
    }

    private long highestEquivalentValueFromIndex(int index) {
        if (index < subBucketCount) {
            return index;
        }
        int bucketIndex = (index >>> subBucketHalfCountMagnitude) - 1;
        int subBucketIndex = (index & (subBucketHalfCount - 1)) + subBucketHalfCount;
        long lowest = ((long) subBucketIndex) << bucketIndex;
        return lowest + (1L << bucketIndex) - 1L;
    }

    private double medianEquivalentValueFromIndex(int index) {
        if (index < subBucketCount) {
            return index;
        }
        int bucketIndex = (index >>> subBucketHalfCountMagnitude) - 1;
        int subBucketIndex = (index & (subBucketHalfCount - 1)) + subBucketHalfCount;
        long lowest = ((long) subBucketIndex) << bucketIndex;
        return lowest + ((1L << bucketIndex) * 0.5);
    }
}

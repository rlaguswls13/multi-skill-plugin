package com.msp.prob.welford;

import java.util.Objects;

/**
 * Numerically stable single-pass online statistics accumulator using Welford's algorithm (1962)
 * for incremental updates and Chan's parallel algorithm (1979) for exact O(1) merging of partitions.
 *
 * <p>Avoids catastrophic cancellation that occurs with naive {@code E[X^2] - E[X]^2} formulas
 * when values have a large offset (e.g. {@code 1e9 + x}).
 */
public final class WelfordStats {

    private long count;
    private double mean;
    private double m2;
    private double min = Double.POSITIVE_INFINITY;
    private double max = Double.NEGATIVE_INFINITY;

    public WelfordStats() {
    }

    /**
     * Convenience factory that initializes an accumulator with all given finite values.
     */
    public static WelfordStats of(double... values) {
        Objects.requireNonNull(values, "values must not be null");
        WelfordStats stats = new WelfordStats();
        stats.addAll(values);
        return stats;
    }

    /**
     * Adds a single finite observation in O(1) time and O(1) memory.
     *
     * @param value finite double observation
     */
    public void add(double value) {
        if (!Double.isFinite(value)) {
            throw new IllegalArgumentException("value must be finite, got: " + value);
        }
        count++;
        if (count == 1L) {
            mean = value;
            m2 = 0.0;
            min = value;
            max = value;
        } else {
            double delta = value - mean;
            mean += delta / count;
            double delta2 = value - mean;
            m2 += delta * delta2;
            if (value < min) {
                min = value;
            }
            if (value > max) {
                max = value;
            }
        }
    }

    /**
     * Adds all finite values in the array.
     */
    public void addAll(double... values) {
        Objects.requireNonNull(values, "values must not be null");
        for (double v : values) {
            add(v);
        }
    }

    /**
     * Merges another {@link WelfordStats} partition into this instance using Chan's parallel
     * variance algorithm in O(1) time.
     *
     * @param other another accumulator (must not be null)
     * @return this instance for fluent chaining
     */
    public WelfordStats merge(WelfordStats other) {
        Objects.requireNonNull(other, "other must not be null");
        if (other.count == 0L) {
            return this;
        }
        // Snapshot other fields to safely support self-merge (a.merge(a))
        long otherCount = other.count;
        double otherMean = other.mean;
        double otherM2 = other.m2;
        double otherMin = other.min;
        double otherMax = other.max;

        if (this.count == 0L) {
            this.count = otherCount;
            this.mean = otherMean;
            this.m2 = otherM2;
            this.min = otherMin;
            this.max = otherMax;
            return this;
        }

        long combinedCount = Math.addExact(this.count, otherCount);
        double delta = otherMean - this.mean;
        double combinedMean = this.mean + delta * ((double) otherCount / combinedCount);
        double combinedM2 = this.m2 + otherM2
                + delta * delta * ((double) this.count * (double) otherCount / combinedCount);

        this.count = combinedCount;
        this.mean = combinedMean;
        this.m2 = combinedM2;
        this.min = Math.min(this.min, otherMin);
        this.max = Math.max(this.max, otherMax);
        return this;
    }

    /**
     * Combines two {@link WelfordStats} partitions into a new instance without mutating either.
     */
    public static WelfordStats combine(WelfordStats first, WelfordStats second) {
        Objects.requireNonNull(first, "first must not be null");
        Objects.requireNonNull(second, "second must not be null");
        WelfordStats combined = new WelfordStats();
        combined.merge(first);
        combined.merge(second);
        return combined;
    }

    public long count() {
        return count;
    }

    public boolean isEmpty() {
        return count == 0L;
    }

    public double mean() {
        return count == 0L ? Double.NaN : mean;
    }

    /**
     * Sum of squared deviations from the mean ({@code M2}).
     */
    public double sumOfSquaredDeviations() {
        return m2;
    }

    /**
     * Population variance ({@code M2 / N}), or {@code Double.NaN} when empty.
     */
    public double populationVariance() {
        return count == 0L ? Double.NaN : Math.max(0.0, m2 / count);
    }

    /**
     * Unbiased sample variance ({@code M2 / (N - 1)}), or {@code Double.NaN} when {@code count < 2}.
     */
    public double sampleVariance() {
        return count < 2L ? Double.NaN : Math.max(0.0, m2 / (count - 1L));
    }

    /**
     * Population standard deviation, or {@code Double.NaN} when empty.
     */
    public double populationStdDev() {
        return count == 0L ? Double.NaN : Math.sqrt(populationVariance());
    }

    /**
     * Sample standard deviation, or {@code Double.NaN} when {@code count < 2}.
     */
    public double sampleStdDev() {
        return count < 2L ? Double.NaN : Math.sqrt(sampleVariance());
    }

    public double min() {
        return count == 0L ? Double.NaN : min;
    }

    public double max() {
        return count == 0L ? Double.NaN : max;
    }

    public StatsSnapshot snapshot() {
        return new StatsSnapshot(
                count,
                mean(),
                populationVariance(),
                sampleVariance(),
                populationStdDev(),
                sampleStdDev(),
                min(),
                max()
        );
    }

    public void reset() {
        count = 0L;
        mean = 0.0;
        m2 = 0.0;
        min = Double.POSITIVE_INFINITY;
        max = Double.NEGATIVE_INFINITY;
    }
}

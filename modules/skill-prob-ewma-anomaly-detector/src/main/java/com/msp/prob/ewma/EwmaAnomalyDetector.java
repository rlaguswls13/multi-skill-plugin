package com.msp.prob.ewma;

/**
 * Pure Java EWMA (Exponentially Weighted Moving Average &amp; Variance) streaming anomaly detector.
 */
public final class EwmaAnomalyDetector {

    public record ObservationResult(double value, double ewmaMean, double ewmaStdDev, double zScore, boolean anomaly) {}

    private final double alpha;
    private final double zThreshold;
    private final int warmupCount;
    private long count;
    private double mean;
    private double variance;

    public EwmaAnomalyDetector(double alpha, double zThreshold, int warmupCount) {
        if (alpha <= 0.0 || alpha >= 1.0) throw new IllegalArgumentException("alpha must be in (0, 1)");
        if (zThreshold <= 0.0) throw new IllegalArgumentException("zThreshold must be > 0");
        if (warmupCount < 1) throw new IllegalArgumentException("warmupCount must be >= 1");
        this.alpha = alpha;
        this.zThreshold = zThreshold;
        this.warmupCount = warmupCount;
    }

    public ObservationResult observe(double value) {
        if (count == 0) {
            count = 1;
            mean = value;
            variance = 0.0;
            return new ObservationResult(value, mean, 0.0, 0.0, false);
        }
        double stdBefore = Math.sqrt(variance);
        double z = stdBefore > 1e-12 ? Math.abs(value - mean) / stdBefore : 0.0;
        boolean anomaly = count >= warmupCount && stdBefore > 1e-12 && z > zThreshold;

        double diff = value - mean;
        double incr = alpha * diff;
        mean += incr;
        variance = (1.0 - alpha) * (variance + diff * incr);
        count++;

        return new ObservationResult(value, mean, Math.sqrt(variance), z, anomaly);
    }

    public double currentMean() { return mean; }
    public double currentStdDev() { return Math.sqrt(variance); }
    public long count() { return count; }
}

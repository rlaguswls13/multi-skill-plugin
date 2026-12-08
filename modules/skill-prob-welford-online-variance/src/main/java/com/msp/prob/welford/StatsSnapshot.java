package com.msp.prob.welford;

/**
 * Immutable snapshot of online statistics produced by {@link WelfordStats}.
 */
public record StatsSnapshot(
        long count,
        double mean,
        double populationVariance,
        double sampleVariance,
        double populationStdDev,
        double sampleStdDev,
        double min,
        double max
) {
}

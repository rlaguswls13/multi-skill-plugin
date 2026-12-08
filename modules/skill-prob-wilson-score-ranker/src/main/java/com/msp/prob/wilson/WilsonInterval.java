package com.msp.prob.wilson;

/**
 * Immutable Wilson Score binomial confidence interval.
 *
 * @param positives     number of positive votes / successes
 * @param negatives     number of negative votes / failures
 * @param zScore        standard normal quantile (e.g. 1.959964 for 95%, 2.575829 for 99%)
 * @param observedRatio raw positive ratio {@code positives / total} (or {@code 0.0} if total == 0)
 * @param lowerBound    Wilson lower confidence bound in {@code [0, 1]}
 * @param upperBound    Wilson upper confidence bound in {@code [0, 1]}
 */
public record WilsonInterval(
        long positives,
        long negatives,
        double zScore,
        double observedRatio,
        double lowerBound,
        double upperBound
) {
    public long total() {
        return positives + negatives;
    }

    public double width() {
        return upperBound - lowerBound;
    }
}

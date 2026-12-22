package com.msp.obs.canary;

import java.util.Arrays;
import java.util.Objects;

/**
 * Automated Baseline vs Canary metric evaluator combining non-parametric Mann-Whitney U
 * rank-sum statistics with P95 latency regression thresholds to issue {@code PROMOTE},
 * {@code HOLD}, or {@code ROLLBACK} verdicts.
 */
public final class CanaryMetricComparator {

    public enum Verdict { PROMOTE, HOLD, ROLLBACK }

    public record ComparisonReport(
            double baselineP95,
            double canaryP95,
            double regressionRatio,
            double mannWhitneyU,
            double zScore,
            Verdict verdict) {}

    private CanaryMetricComparator() {}

    public static ComparisonReport compareLowerIsBetter(
            double[] baseline, double[] canary, double maxRegressionRatio, double zThreshold) {
        Objects.requireNonNull(baseline, "baseline cannot be null");
        Objects.requireNonNull(canary, "canary cannot be null");
        if (baseline.length < 2 || canary.length < 2) {
            throw new IllegalArgumentException("Both baseline and canary require at least 2 samples");
        }
        double baseP95 = percentile(baseline, 0.95);
        double canP95 = percentile(canary, 0.95);
        double ratio = baseP95 == 0.0 ? (canP95 == 0.0 ? 1.0 : Double.POSITIVE_INFINITY) : canP95 / baseP95;

        double uCanary = 0.0;
        for (double c : canary) {
            for (double b : baseline) {
                if (c > b) uCanary += 1.0;
                else if (c == b) uCanary += 0.5;
            }
        }
        double n1 = baseline.length;
        double n2 = canary.length;
        double meanU = (n1 * n2) / 2.0;
        double stdU = Math.sqrt((n1 * n2 * (n1 + n2 + 1.0)) / 12.0);
        double z = stdU == 0.0 ? 0.0 : (uCanary - meanU) / stdU;

        Verdict verdict;
        if (ratio > maxRegressionRatio && z > zThreshold) {
            verdict = Verdict.ROLLBACK;
        } else if (ratio > maxRegressionRatio || z > zThreshold) {
            verdict = Verdict.HOLD;
        } else {
            verdict = Verdict.PROMOTE;
        }
        return new ComparisonReport(baseP95, canP95, ratio, uCanary, z, verdict);
    }

    private static double percentile(double[] values, double q) {
        double[] sorted = Arrays.copyOf(values, values.length);
        Arrays.sort(sorted);
        int idx = Math.min(sorted.length - 1, (int) Math.ceil(q * sorted.length) - 1);
        return sorted[Math.max(0, idx)];
    }
}

package com.msp.test.perfgate;

import java.util.Arrays;
import java.util.Objects;

/**
 * Evaluates candidate latency samples against a baseline using nearest-rank P95 percentiles
 * and fails the gate when regression exceeds the configured relative threshold.
 */
public final class PerfRegressionGate {

    public record GateResult(
            boolean passed,
            double baselineP95,
            double candidateP95,
            double regressionRatio,
            String reason) {}

    private PerfRegressionGate() {
    }

    public static GateResult evaluateP95(double[] baselineSamples, double[] candidateSamples, double maxRegressionRatio) {
        Objects.requireNonNull(baselineSamples, "baselineSamples must not be null");
        Objects.requireNonNull(candidateSamples, "candidateSamples must not be null");
        if (baselineSamples.length == 0 || candidateSamples.length == 0) {
            throw new IllegalArgumentException("Sample arrays must not be empty");
        }
        if (maxRegressionRatio < 0.0) {
            throw new IllegalArgumentException("maxRegressionRatio must be >= 0");
        }
        double baseP95 = percentile(baselineSamples, 95.0);
        double candP95 = percentile(candidateSamples, 95.0);
        double ratio = baseP95 == 0.0 ? (candP95 == 0.0 ? 0.0 : Double.POSITIVE_INFINITY) : (candP95 - baseP95) / baseP95;
        boolean passed = ratio <= maxRegressionRatio;
        String reason = passed
                ? "P95 within budget"
                : String.format("P95 regressed by %.2f%% (limit %.2f%%)", ratio * 100.0, maxRegressionRatio * 100.0);
        return new GateResult(passed, baseP95, candP95, ratio, reason);
    }

    public static double percentile(double[] samples, double p) {
        if (samples == null || samples.length == 0) {
            throw new IllegalArgumentException("samples must not be empty");
        }
        if (p <= 0.0 || p > 100.0) {
            throw new IllegalArgumentException("p must be in (0, 100]");
        }
        double[] sorted = Arrays.copyOf(samples, samples.length);
        Arrays.sort(sorted);
        int idx = (int) Math.ceil((p / 100.0) * sorted.length) - 1;
        return sorted[Math.max(0, Math.min(idx, sorted.length - 1))];
    }
}

package com.msp.fin.varcalc;

import java.util.Arrays;
import java.util.Objects;

/**
 * Financial risk Value-at-Risk (VaR) and Expected Shortfall (CVaR) calculator supporting both
 * non-parametric Historical Simulation and Gaussian Parametric VaR at 95% and 99% confidence.
 */
public final class ValueAtRiskCalculator {

    public enum ConfidenceLevel {
        CL_95(0.95, 1.6448536269514722),
        CL_99(0.99, 2.3263478740408408);

        final double level;
        final double zScore;

        ConfidenceLevel(double level, double zScore) {
            this.level = level;
            this.zScore = zScore;
        }
    }

    public record VarReport(double historicalVarAmount, double conditionalVarAmount, double parametricVarAmount) {}

    private ValueAtRiskCalculator() {}

    public static VarReport compute(double portfolioValue, double[] dailyReturns, ConfidenceLevel confidence) {
        if (portfolioValue <= 0) {
            throw new IllegalArgumentException("portfolioValue must be positive");
        }
        Objects.requireNonNull(dailyReturns, "dailyReturns cannot be null");
        Objects.requireNonNull(confidence, "confidence cannot be null");
        if (dailyReturns.length < 5) {
            throw new IllegalArgumentException("dailyReturns requires at least 5 observations");
        }
        double[] sorted = Arrays.copyOf(dailyReturns, dailyReturns.length);
        Arrays.sort(sorted);

        double alpha = 1.0 - confidence.level;
        int tailIdx = Math.max(0, (int) Math.floor(alpha * sorted.length));
        double histLossRate = Math.max(0.0, -sorted[tailIdx]);

        int cvarCount = Math.max(1, tailIdx + 1);
        double tailSum = 0.0;
        for (int i = 0; i < cvarCount; i++) {
            tailSum += sorted[i];
        }
        double cvarLossRate = Math.max(0.0, -(tailSum / cvarCount));

        double mean = 0.0;
        for (double r : dailyReturns) mean += r;
        mean /= dailyReturns.length;
        double ss = 0.0;
        for (double r : dailyReturns) {
            double d = r - mean;
            ss += d * d;
        }
        double std = Math.sqrt(ss / (dailyReturns.length - 1));
        double paramLossRate = Math.max(0.0, -(mean - confidence.zScore * std));

        return new VarReport(
                portfolioValue * histLossRate,
                portfolioValue * cvarLossRate,
                portfolioValue * paramLossRate);
    }
}

package com.msp.prob.benford;

import java.util.List;
import java.util.Objects;

/**
 * Pure Java 21 Benford's Law leading-digit frequency and chi-square anomaly detector.
 */
public final class BenfordLawFraudChecker {

    private static final double[] EXPECTED = new double[10];

    static {
        for (int d = 1; d <= 9; d++) {
            EXPECTED[d] = Math.log10(1.0 + (1.0 / d));
        }
    }

    public record BenfordReport(
            int sampleCount,
            double[] observedProportions,
            double[] expectedProportions,
            double chiSquareStatistic,
            boolean suspicious) {
    }

    private BenfordLawFraudChecker() {
    }

    /** Evaluates numbers against Benford's Law; critical chi-square (df=8, p=0.05) = 15.507. */
    public static BenfordReport evaluate(List<Double> values, double chiSquareThreshold) {
        Objects.requireNonNull(values, "values must not be null");
        long[] counts = new long[10];
        int n = 0;
        for (Double v : values) {
            if (v == null || !Double.isFinite(v) || v == 0.0) continue;
            int d = leadingDigit(Math.abs(v));
            if (d >= 1 && d <= 9) {
                counts[d]++;
                n++;
            }
        }
        double[] observed = new double[10];
        double chi2 = 0.0;
        if (n > 0) {
            for (int d = 1; d <= 9; d++) {
                observed[d] = (double) counts[d] / n;
                double expCount = n * EXPECTED[d];
                double diff = counts[d] - expCount;
                chi2 += (diff * diff) / expCount;
            }
        }
        return new BenfordReport(n, observed, EXPECTED.clone(), chi2, n > 0 && chi2 > chiSquareThreshold);
    }

    private static int leadingDigit(double absVal) {
        while (absVal < 1.0) absVal *= 10.0;
        while (absVal >= 10.0) absVal /= 10.0;
        return (int) Math.floor(absVal);
    }
}

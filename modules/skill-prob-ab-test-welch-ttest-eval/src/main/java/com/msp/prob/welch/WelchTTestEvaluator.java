package com.msp.prob.welch;

import java.util.Objects;

/**
 * Two-sample Welch's t-test evaluator for continuous A/B test metrics with unequal variances,
 * computing t-statistic, Welch-Satterthwaite degrees of freedom, and two-tailed p-value.
 */
public final class WelchTTestEvaluator {

    public record TTestResult(
            double meanA,
            double meanB,
            double tStatistic,
            double degreesOfFreedom,
            double twoTailedPValue,
            boolean statisticallySignificant) {}

    private WelchTTestEvaluator() {}

    public static TTestResult evaluate(double[] sampleA, double[] sampleB, double alpha) {
        Objects.requireNonNull(sampleA, "sampleA cannot be null");
        Objects.requireNonNull(sampleB, "sampleB cannot be null");
        if (sampleA.length < 2 || sampleB.length < 2) {
            throw new IllegalArgumentException("Each sample requires at least 2 observations");
        }
        double meanA = mean(sampleA);
        double meanB = mean(sampleB);
        double varA = sampleVariance(sampleA, meanA);
        double varB = sampleVariance(sampleB, meanB);
        return evaluateSummary(meanA, varA, sampleA.length, meanB, varB, sampleB.length, alpha);
    }

    public static TTestResult evaluateSummary(
            double meanA, double varA, int nA, double meanB, double varB, int nB, double alpha) {
        if (nA < 2 || nB < 2) {
            throw new IllegalArgumentException("Sample sizes must be >= 2");
        }
        if (varA < 0 || varB < 0 || alpha <= 0 || alpha >= 1) {
            throw new IllegalArgumentException("Invalid variance or alpha");
        }
        double seA = varA / nA;
        double seB = varB / nB;
        double seSum = seA + seB;
        if (seSum == 0.0) {
            double p = (meanA == meanB) ? 1.0 : 0.0;
            return new TTestResult(meanA, meanB, meanA == meanB ? 0.0 : Double.POSITIVE_INFINITY, nA + nB - 2.0, p, p < alpha);
        }
        double t = (meanB - meanA) / Math.sqrt(seSum);
        double df = (seSum * seSum) / ((seA * seA) / (nA - 1.0) + (seB * seB) / (nB - 1.0));
        double pValue = twoTailedPValue(Math.abs(t), df);
        return new TTestResult(meanA, meanB, t, df, pValue, pValue < alpha);
    }

    private static double mean(double[] arr) {
        double s = 0;
        for (double v : arr) {
            s += v;
        }
        return s / arr.length;
    }

    private static double sampleVariance(double[] arr, double mean) {
        double ss = 0;
        for (double v : arr) {
            double d = v - mean;
            ss += d * d;
        }
        return ss / (arr.length - 1);
    }

    /**
     * Two-tailed Student-t p-value via numerical integration of the t-PDF (Simpson's rule)
     * for moderate df, or normal approximation for df > 200.
     */
    private static double twoTailedPValue(double absT, double df) {
        if (df > 200.0) {
            return Math.max(0.0, Math.min(1.0, erfc(absT / Math.sqrt(2.0))));
        }
        // P(|T| >= absT) = 1 - 2 * integral_0^absT pdf(x) dx
        int steps = 400;
        double h = absT / steps;
        double logNorm = logGamma((df + 1.0) / 2.0) - logGamma(df / 2.0) - 0.5 * Math.log(df * Math.PI);
        double sum = tPdf(0.0, df, logNorm) + tPdf(absT, df, logNorm);
        for (int i = 1; i < steps; i++) {
            double x = i * h;
            sum += ((i % 2 == 0) ? 2.0 : 4.0) * tPdf(x, df, logNorm);
        }
        double cdfHalf = (h / 3.0) * sum;
        double p = 1.0 - 2.0 * cdfHalf;
        return Math.max(0.0, Math.min(1.0, p));
    }

    private static double tPdf(double x, double df, double logNorm) {
        return Math.exp(logNorm - ((df + 1.0) / 2.0) * Math.log(1.0 + (x * x) / df));
    }

    private static double logGamma(double z) {
        // Lanczos approximation (g = 7)
        double[] p = {
                0.99999999999980993, 676.5203681218851, -1259.1392167224028,
                771.32342877765313, -176.61502916214059, 12.507343278686905,
                -0.13857109526572012, 9.9843695780195716e-6, 1.5056327351493116e-7
        };
        double x = p[0];
        double zm1 = z - 1.0;
        for (int i = 1; i < p.length; i++) {
            x += p[i] / (zm1 + i);
        }
        double t = zm1 + 7.5;
        return 0.5 * Math.log(2.0 * Math.PI) + (zm1 + 0.5) * Math.log(t) - t + Math.log(x);
    }

    private static double erfc(double z) {
        double t = 1.0 / (1.0 + 0.5 * Math.abs(z));
        double ans = t * Math.exp(-z * z - 1.26551223 + t * (1.00002368 + t * (0.37409196 + t * (0.09678418
                + t * (-0.18628806 + t * (0.27886807 + t * (-1.13520398 + t * (1.48851587
                + t * (-0.82215223 + t * 0.17087277)))))))));
        return z >= 0 ? ans : 2.0 - ans;
    }
}

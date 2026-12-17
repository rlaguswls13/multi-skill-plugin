package com.msp.prob.chisquare;

/**
 * Pure Java A/B Test 2x2 Pearson Chi-Square significance evaluator (df = 1).
 * Computes conversion rates, relative lift, chi-square statistic, and two-tailed p-value via erfc approximation.
 */
public final class AbTestChiSquareEvaluator {

    public record EvaluationResult(
            double controlRate,
            double treatmentRate,
            double relativeLift,
            double chiSquare,
            double pValue,
            boolean statisticallySignificant
    ) {}

    private AbTestChiSquareEvaluator() {
    }

    public static EvaluationResult evaluate(
            long controlConversions,
            long controlTrials,
            long treatmentConversions,
            long treatmentTrials,
            double alpha
    ) {
        if (controlTrials <= 0 || treatmentTrials <= 0) {
            throw new IllegalArgumentException("Trials must be > 0");
        }
        if (controlConversions < 0 || controlConversions > controlTrials
                || treatmentConversions < 0 || treatmentConversions > treatmentTrials) {
            throw new IllegalArgumentException("Conversions must be within [0, trials]");
        }
        if (alpha <= 0.0 || alpha >= 1.0) {
            throw new IllegalArgumentException("alpha must be in (0, 1)");
        }

        double pA = (double) controlConversions / controlTrials;
        double pB = (double) treatmentConversions / treatmentTrials;
        double lift = pA == 0.0 ? (pB > 0.0 ? Double.POSITIVE_INFINITY : 0.0) : (pB - pA) / pA;

        double a = controlConversions;
        double b = controlTrials - controlConversions;
        double c = treatmentConversions;
        double d = treatmentTrials - treatmentConversions;
        double n = controlTrials + treatmentTrials;

        double denom = (a + b) * (c + d) * (a + c) * (b + d);
        double chi2 = denom == 0.0 ? 0.0 : (n * Math.pow(a * d - b * c, 2.0)) / denom;
        // For df = 1, P(Chi2 >= x) = erfc(sqrt(x / 2))
        double pValue = erfc(Math.sqrt(chi2 / 2.0));
        return new EvaluationResult(pA, pB, lift, chi2, pValue, pValue < alpha);
    }

    /** Abramowitz &amp; Stegun 7.1.26 complementary error function approximation (max error ~1.5e-7). */
    private static double erfc(double x) {
        double z = Math.abs(x);
        double t = 1.0 / (1.0 + 0.3275911 * z);
        double poly = t * (0.254829592
                + t * (-0.284496736
                + t * (1.421413741
                + t * (-1.453152027
                + t * 1.061405429))));
        double res = poly * Math.exp(-z * z);
        return x >= 0.0 ? res : 2.0 - res;
    }
}

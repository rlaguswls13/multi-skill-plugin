package com.msp.prob.samplesize;

/**
 * Statistical power analysis calculator estimating required sample size per variant for
 * two-tailed A/B conversion rate (proportion) tests and continuous mean tests.
 */
public final class AbTestSampleSizeCalculator {

    private AbTestSampleSizeCalculator() {}

    public static long forProportions(double baselineRate, double minimumDetectableEffect, double alpha, double power) {
        if (baselineRate <= 0.0 || baselineRate >= 1.0) {
            throw new IllegalArgumentException("baselineRate must be in (0, 1)");
        }
        double p2 = baselineRate + minimumDetectableEffect;
        if (minimumDetectableEffect == 0.0 || p2 <= 0.0 || p2 >= 1.0) {
            throw new IllegalArgumentException("baselineRate + MDE must be in (0, 1) and MDE != 0");
        }
        validateAlphaPower(alpha, power);

        double zAlpha = inverseNormalCdf(1.0 - alpha / 2.0);
        double zBeta = inverseNormalCdf(power);
        double pBar = (baselineRate + p2) / 2.0;

        double num = zAlpha * Math.sqrt(2.0 * pBar * (1.0 - pBar))
                + zBeta * Math.sqrt(baselineRate * (1.0 - baselineRate) + p2 * (1.0 - p2));
        double n = (num * num) / (minimumDetectableEffect * minimumDetectableEffect);
        return (long) Math.ceil(n);
    }

    public static long forMeans(double stdDev, double minimumDetectableEffect, double alpha, double power) {
        if (stdDev <= 0.0 || minimumDetectableEffect == 0.0) {
            throw new IllegalArgumentException("stdDev must be > 0 and MDE != 0");
        }
        validateAlphaPower(alpha, power);
        double zAlpha = inverseNormalCdf(1.0 - alpha / 2.0);
        double zBeta = inverseNormalCdf(power);
        double ratio = (zAlpha + zBeta) * stdDev / Math.abs(minimumDetectableEffect);
        return (long) Math.ceil(2.0 * ratio * ratio);
    }

    private static void validateAlphaPower(double alpha, double power) {
        if (alpha <= 0.0 || alpha >= 1.0 || power <= 0.0 || power >= 1.0) {
            throw new IllegalArgumentException("alpha and power must be in (0, 1)");
        }
    }

    /** Acklam's rational approximation for the standard normal quantile function. */
    public static double inverseNormalCdf(double p) {
        if (p <= 0.0 || p >= 1.0) {
            throw new IllegalArgumentException("p must be in (0, 1)");
        }
        double[] a = {-3.969683028665376e+01, 2.209460984245205e+02, -2.759285104469687e+02,
                1.383577518672690e+02, -3.066479806614716e+01, 2.506628277459239e+00};
        double[] b = {-5.447609879822406e+01, 1.615858368580409e+02, -1.556989798598866e+02,
                6.680131188771972e+01, -1.328068155288572e+01};
        double[] c = {-7.784894002430293e-03, -3.223964580411365e-01, -2.400758277161838e+00,
                -2.549732539343734e+00, 4.374664141464968e+00, 2.938163982698783e+00};
        double[] d = {7.784695709041462e-03, 3.224671290700398e-01, 2.445134137142996e+00, 3.754408661907416e+00};

        double pLow = 0.02425;
        double pHigh = 1.0 - pLow;
        if (p < pLow) {
            double q = Math.sqrt(-2.0 * Math.log(p));
            return (((((c[0] * q + c[1]) * q + c[2]) * q + c[3]) * q + c[4]) * q + c[5])
                    / ((((d[0] * q + d[1]) * q + d[2]) * q + d[3]) * q + 1.0);
        } else if (p <= pHigh) {
            double q = p - 0.5;
            double r = q * q;
            return (((((a[0] * r + a[1]) * r + a[2]) * r + a[3]) * r + a[4]) * r + a[5]) * q
                    / (((((b[0] * r + b[1]) * r + b[2]) * r + b[3]) * r + b[4]) * r + 1.0);
        } else {
            double q = Math.sqrt(-2.0 * Math.log(1.0 - p));
            return -(((((c[0] * q + c[1]) * q + c[2]) * q + c[3]) * q + c[4]) * q + c[5])
                    / ((((d[0] * q + d[1]) * q + d[2]) * q + d[3]) * q + 1.0);
        }
    }
}

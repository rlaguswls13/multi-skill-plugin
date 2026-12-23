package com.msp.prob.olsreg;

import java.util.Objects;

/**
 * Pure Java 21 simple Ordinary Least Squares (OLS) linear regression calculator.
 */
public final class LinearRegressionOls {

    public record RegressionModel(double slope, double intercept, double rSquared) {
        public double predict(double x) {
            return slope * x + intercept;
        }
    }

    private LinearRegressionOls() {
    }

    public static RegressionModel fit(double[] x, double[] y) {
        Objects.requireNonNull(x, "x must not be null");
        Objects.requireNonNull(y, "y must not be null");
        if (x.length != y.length || x.length < 2) {
            throw new IllegalArgumentException("Require equal-length arrays with at least 2 points");
        }
        int n = x.length;
        double sumX = 0, sumY = 0;
        for (int i = 0; i < n; i++) {
            sumX += x[i];
            sumY += y[i];
        }
        double meanX = sumX / n;
        double meanY = sumY / n;

        double sxx = 0, sxy = 0, syy = 0;
        for (int i = 0; i < n; i++) {
            double dx = x[i] - meanX;
            double dy = y[i] - meanY;
            sxx += dx * dx;
            sxy += dx * dy;
            syy += dy * dy;
        }
        if (sxx == 0.0) {
            throw new IllegalArgumentException("Cannot fit regression when all x values are identical");
        }
        double slope = sxy / sxx;
        double intercept = meanY - slope * meanX;
        double r2 = syy == 0.0 ? 1.0 : (sxy * sxy) / (sxx * syy);
        return new RegressionModel(slope, intercept, r2);
    }
}

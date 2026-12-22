package com.msp.math.cubicspline;

import java.util.Arrays;

/**
 * Natural Cubic Spline interpolator ({@code S''(x_0) = S''(x_n) = 0}) solved in O(n) via
 * the Thomas tridiagonal algorithm for smooth {@code C^2} curve interpolation.
 */
public final class NaturalCubicSplineInterpolator {

    private final double[] x;
    private final double[] a;
    private final double[] b;
    private final double[] c;
    private final double[] d;

    private NaturalCubicSplineInterpolator(double[] x, double[] a, double[] b, double[] c, double[] d) {
        this.x = x;
        this.a = a;
        this.b = b;
        this.c = c;
        this.d = d;
    }

    public static NaturalCubicSplineInterpolator fit(double[] xVals, double[] yVals) {
        if (xVals == null || yVals == null || xVals.length != yVals.length || xVals.length < 3) {
            throw new IllegalArgumentException("Requires matching x/y arrays with at least 3 points");
        }
        int n = xVals.length - 1;
        for (int i = 0; i < n; i++) {
            if (xVals[i + 1] <= xVals[i]) {
                throw new IllegalArgumentException("x values must be strictly increasing");
            }
        }
        double[] h = new double[n];
        for (int i = 0; i < n; i++) h[i] = xVals[i + 1] - xVals[i];

        double[] alpha = new double[n];
        for (int i = 1; i < n; i++) {
            alpha[i] = (3.0 / h[i]) * (yVals[i + 1] - yVals[i]) - (3.0 / h[i - 1]) * (yVals[i] - yVals[i - 1]);
        }

        double[] l = new double[n + 1];
        double[] mu = new double[n + 1];
        double[] z = new double[n + 1];
        l[0] = 1.0;

        for (int i = 1; i < n; i++) {
            l[i] = 2.0 * (xVals[i + 1] - xVals[i - 1]) - h[i - 1] * mu[i - 1];
            mu[i] = h[i] / l[i];
            z[i] = (alpha[i] - h[i - 1] * z[i - 1]) / l[i];
        }
        l[n] = 1.0;

        double[] c = new double[n + 1];
        double[] b = new double[n];
        double[] d = new double[n];
        for (int j = n - 1; j >= 0; j--) {
            c[j] = z[j] - mu[j] * c[j + 1];
            b[j] = (yVals[j + 1] - yVals[j]) / h[j] - h[j] * (c[j + 1] + 2.0 * c[j]) / 3.0;
            d[j] = (c[j + 1] - c[j]) / (3.0 * h[j]);
        }
        return new NaturalCubicSplineInterpolator(
                Arrays.copyOf(xVals, xVals.length), Arrays.copyOf(yVals, yVals.length), b, c, d);
    }

    public double interpolate(double xVal) {
        if (xVal < x[0] || xVal > x[x.length - 1]) {
            throw new IllegalArgumentException("xVal out of interpolation domain: " + xVal);
        }
        int idx = Arrays.binarySearch(x, xVal);
        if (idx >= 0) {
            return a[idx];
        }
        int seg = Math.min(b.length - 1, Math.max(0, -idx - 2));
        double dx = xVal - x[seg];
        return a[seg] + b[seg] * dx + c[seg] * dx * dx + d[seg] * dx * dx * dx;
    }
}

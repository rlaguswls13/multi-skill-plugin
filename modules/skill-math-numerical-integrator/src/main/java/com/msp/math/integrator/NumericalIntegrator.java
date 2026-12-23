package com.msp.math.integrator;

import java.util.Objects;
import java.util.function.DoubleUnaryOperator;

/**
 * Pure Java numerical definite integrator supporting Composite Simpson's 1/3 rule,
 * 5-point Gauss-Legendre quadrature, and recursive Adaptive Simpson integration.
 */
public final class NumericalIntegrator {

    private static final double[] GL5_NODES = {
            -0.9061798459386640,
            -0.5384693101056831,
            0.0,
            0.5384693101056831,
            0.9061798459386640
    };

    private static final double[] GL5_WEIGHTS = {
            0.2369268850561891,
            0.4786286704993665,
            0.5688888888888889,
            0.4786286704993665,
            0.2369268850561891
    };

    private NumericalIntegrator() {
    }

    public static double simpson(DoubleUnaryOperator f, double a, double b, int intervals) {
        Objects.requireNonNull(f, "f must not be null");
        if (intervals < 2 || intervals % 2 != 0) {
            throw new IllegalArgumentException("intervals must be an even integer >= 2");
        }
        double h = (b - a) / intervals;
        double sum = f.applyAsDouble(a) + f.applyAsDouble(b);
        for (int i = 1; i < intervals; i++) {
            double x = a + i * h;
            sum += (i % 2 == 0 ? 2.0 : 4.0) * f.applyAsDouble(x);
        }
        return sum * h / 3.0;
    }

    public static double gaussLegendre5(DoubleUnaryOperator f, double a, double b) {
        Objects.requireNonNull(f, "f must not be null");
        double half = 0.5 * (b - a);
        double mid = 0.5 * (a + b);
        double sum = 0.0;
        for (int i = 0; i < GL5_NODES.length; i++) {
            sum += GL5_WEIGHTS[i] * f.applyAsDouble(mid + half * GL5_NODES[i]);
        }
        return half * sum;
    }

    public static double adaptiveSimpson(DoubleUnaryOperator f, double a, double b, double tolerance, int maxDepth) {
        Objects.requireNonNull(f, "f must not be null");
        if (tolerance <= 0.0 || maxDepth < 1) {
            throw new IllegalArgumentException("tolerance must be > 0 and maxDepth >= 1");
        }
        double fa = f.applyAsDouble(a);
        double fb = f.applyAsDouble(b);
        double mid = 0.5 * (a + b);
        double fm = f.applyAsDouble(mid);
        double whole = (b - a) * (fa + 4.0 * fm + fb) / 6.0;
        return adaptiveStep(f, a, b, fa, fm, fb, whole, tolerance, maxDepth);
    }

    private static double adaptiveStep(
            DoubleUnaryOperator f, double a, double b,
            double fa, double fm, double fb, double whole,
            double tol, int depth) {
        double mid = 0.5 * (a + b);
        double leftMid = 0.5 * (a + mid);
        double rightMid = 0.5 * (mid + b);
        double flm = f.applyAsDouble(leftMid);
        double frm = f.applyAsDouble(rightMid);
        double left = (mid - a) * (fa + 4.0 * flm + fm) / 6.0;
        double right = (b - mid) * (fm + 4.0 * frm + fb) / 6.0;
        double delta = left + right - whole;
        if (depth <= 0 || Math.abs(delta) <= 15.0 * tol) {
            return left + right + delta / 15.0;
        }
        return adaptiveStep(f, a, mid, fa, flm, fm, left, tol * 0.5, depth - 1)
                + adaptiveStep(f, mid, b, fm, frm, fb, right, tol * 0.5, depth - 1);
    }
}

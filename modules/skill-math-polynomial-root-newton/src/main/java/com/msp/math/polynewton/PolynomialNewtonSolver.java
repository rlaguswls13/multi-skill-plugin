package com.msp.math.polynewton;

import java.util.Arrays;

/**
 * Polynomial math engine (coefficients in descending degree order: {@code c[0]*x^n + ... + c[n]})
 * supporting Horner's evaluation, symbolic differentiation, definite integration, and Newton-Raphson root finding.
 */
public final class PolynomialNewtonSolver {

    private final double[] coeffs;

    public PolynomialNewtonSolver(double... descendingCoeffs) {
        if (descendingCoeffs == null || descendingCoeffs.length == 0) {
            throw new IllegalArgumentException("Coefficients cannot be empty");
        }
        this.coeffs = Arrays.copyOf(descendingCoeffs, descendingCoeffs.length);
    }

    public double evaluate(double x) {
        double acc = 0.0;
        for (double c : coeffs) {
            acc = acc * x + c;
        }
        return acc;
    }

    public PolynomialNewtonSolver derivative() {
        if (coeffs.length == 1) {
            return new PolynomialNewtonSolver(0.0);
        }
        int deg = coeffs.length - 1;
        double[] d = new double[deg];
        for (int i = 0; i < deg; i++) {
            d[i] = coeffs[i] * (deg - i);
        }
        return new PolynomialNewtonSolver(d);
    }

    public double definiteIntegral(double a, double b) {
        int n = coeffs.length;
        double[] anti = new double[n + 1];
        for (int i = 0; i < n; i++) {
            int power = n - i;
            anti[i] = coeffs[i] / power;
        }
        PolynomialNewtonSolver integralPoly = new PolynomialNewtonSolver(anti);
        return integralPoly.evaluate(b) - integralPoly.evaluate(a);
    }

    public double findRoot(double initialGuess, double tolerance, int maxIterations) {
        PolynomialNewtonSolver deriv = derivative();
        double x = initialGuess;
        for (int i = 0; i < maxIterations; i++) {
            double fx = evaluate(x);
            if (Math.abs(fx) <= tolerance) {
                return x;
            }
            double dfx = deriv.evaluate(x);
            if (Math.abs(dfx) < 1e-14) {
                throw new ArithmeticException("Zero derivative encountered at x=" + x);
            }
            double next = x - fx / dfx;
            if (Math.abs(next - x) <= tolerance) {
                return next;
            }
            x = next;
        }
        throw new IllegalStateException("Newton-Raphson did not converge within " + maxIterations + " iterations");
    }
}

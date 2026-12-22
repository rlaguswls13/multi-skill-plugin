package com.msp.math.polynewton;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PolynomialNewtonSolverTest {

    @Test
    void findsSqrt2RootOfXSquaredMinus2() {
        var poly = new PolynomialNewtonSolver(1.0, 0.0, -2.0); // x^2 - 2
        double root = poly.findRoot(1.5, 1e-10, 50);
        assertEquals(Math.sqrt(2.0), root, 1e-9);
    }

    @Test
    void computesHornerEvaluationDerivativeAndDefiniteIntegral() {
        var poly = new PolynomialNewtonSolver(3.0, 2.0, 1.0); // 3x^2 + 2x + 1
        assertEquals(17.0, poly.evaluate(2.0), 1e-9);
        assertEquals(14.0, poly.derivative().evaluate(2.0), 1e-9);
        // Integral of 3x^2 + 2x + 1 from 0 to 2 = [x^3 + x^2 + x]_0^2 = 8 + 4 + 2 = 14
        assertEquals(14.0, poly.definiteIntegral(0.0, 2.0), 1e-9);
    }

    @Test
    void rejectsEmptyCoefficientsOrZeroDerivative() {
        assertThrows(IllegalArgumentException.class, () -> new PolynomialNewtonSolver());
        var flat = new PolynomialNewtonSolver(5.0);
        assertThrows(ArithmeticException.class, () -> flat.findRoot(1.0, 1e-9, 10));
    }
}

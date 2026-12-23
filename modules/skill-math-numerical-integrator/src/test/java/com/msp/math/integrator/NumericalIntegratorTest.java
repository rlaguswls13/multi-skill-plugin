package com.msp.math.integrator;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class NumericalIntegratorTest {

    @Test
    void integratesPolynomialAndTrigWithSimpson() {
        double area = NumericalIntegrator.simpson(Math::sin, 0.0, Math.PI, 100);
        assertEquals(2.0, area, 1e-7);
    }

    @Test
    void gaussLegendre5IsExactForHighDegreePolynomial() {
        // integral of x^8 from 0 to 1 is 1/9
        double area = NumericalIntegrator.gaussLegendre5(x -> Math.pow(x, 8), 0.0, 1.0);
        assertEquals(1.0 / 9.0, area, 1e-12);
    }

    @Test
    void adaptiveSimpsonHandlesSteepGaussianAndRejectsInvalidParams() {
        double area = NumericalIntegrator.adaptiveSimpson(x -> Math.exp(-x * x), 0.0, 1.0, 1e-10, 15);
        assertEquals(0.746824132812, area, 1e-9);
        assertThrows(IllegalArgumentException.class, () -> NumericalIntegrator.simpson(x -> x, 0, 1, 3));
        assertThrows(IllegalArgumentException.class, () -> NumericalIntegrator.adaptiveSimpson(x -> x, 0, 1, 0.0, 5));
    }
}

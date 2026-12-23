package com.msp.fin.blackscholes;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BlackScholesOptionCalculatorTest {

    @Test
    void satisfiesPutCallParity() {
        double s = 100.0, k = 100.0, t = 1.0, r = 0.05, sigma = 0.20;
        double c = BlackScholesOptionCalculator.callPrice(s, k, t, r, sigma);
        double p = BlackScholesOptionCalculator.putPrice(s, k, t, r, sigma);
        assertEquals(s - k * Math.exp(-r * t), c - p, 1e-5);
        assertEquals(10.4506, c, 1e-3);
    }

    @Test
    void computesReasonableCallDelta() {
        double d = BlackScholesOptionCalculator.callDelta(100.0, 100.0, 1.0, 0.05, 0.20);
        assertTrue(d > 0.5 && d < 0.7);
        assertEquals(0.5, BlackScholesOptionCalculator.normalCdf(0.0), 1e-7);
    }

    @Test
    void rejectsNonPositiveInputs() {
        assertThrows(IllegalArgumentException.class,
                () -> BlackScholesOptionCalculator.callPrice(100, 100, 0, 0.05, 0.2));
    }
}

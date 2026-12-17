package com.msp.prob.chisquare;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AbTestChiSquareEvaluatorTest {

    @Test
    void detectsStatisticallySignificantLift() {
        var res = AbTestChiSquareEvaluator.evaluate(100, 1000, 160, 1000, 0.05);
        assertEquals(0.10, res.controlRate(), 1e-9);
        assertEquals(0.16, res.treatmentRate(), 1e-9);
        assertEquals(0.60, res.relativeLift(), 1e-9);
        assertTrue(res.chiSquare() > 15.0);
        assertTrue(res.pValue() < 0.001);
        assertTrue(res.statisticallySignificant());
    }

    @Test
    void identifiesNonSignificantNoise() {
        var res = AbTestChiSquareEvaluator.evaluate(50, 500, 52, 500, 0.05);
        assertFalse(res.statisticallySignificant());
        assertTrue(res.pValue() > 0.5);
    }

    @Test
    void rejectsInvalidCounts() {
        assertThrows(IllegalArgumentException.class,
                () -> AbTestChiSquareEvaluator.evaluate(101, 100, 50, 100, 0.05));
    }
}

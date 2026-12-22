package com.msp.prob.welch;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class WelchTTestEvaluatorTest {

    @Test
    void detectsSignificantDifferenceBetweenDistinctDistributions() {
        double[] control = {10.1, 10.4, 9.8, 10.2, 10.0, 9.9, 10.3, 10.1};
        double[] treatment = {12.5, 12.9, 12.1, 12.7, 12.4, 12.8, 12.2, 12.6};
        var res = WelchTTestEvaluator.evaluate(control, treatment, 0.05);
        assertTrue(res.statisticallySignificant());
        assertTrue(res.tStatistic() > 10.0);
        assertTrue(res.twoTailedPValue() < 0.001);
    }

    @Test
    void reportsNotSignificantForIdenticalMeans() {
        double[] a = {10.0, 12.0, 14.0, 16.0};
        double[] b = {11.0, 13.0, 13.0, 15.0};
        var res = WelchTTestEvaluator.evaluate(a, b, 0.05);
        assertFalse(res.statisticallySignificant());
        assertEquals(0.0, res.tStatistic(), 1e-9);
        assertEquals(1.0, res.twoTailedPValue(), 0.01);
    }

    @Test
    void rejectsSmallSampleOrInvalidAlpha() {
        assertThrows(IllegalArgumentException.class,
                () -> WelchTTestEvaluator.evaluate(new double[]{1.0}, new double[]{2.0, 3.0}, 0.05));
        assertThrows(IllegalArgumentException.class,
                () -> WelchTTestEvaluator.evaluateSummary(1, 1, 10, 2, 1, 10, 1.5));
    }
}

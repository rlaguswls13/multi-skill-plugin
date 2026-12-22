package com.msp.obs.canary;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CanaryMetricComparatorTest {

    @Test
    void promotesHealthyCanaryWithSimilarLatency() {
        double[] base = {10, 11, 12, 13, 14, 15, 16, 17, 18, 20};
        double[] canary = {10, 11, 12, 12, 13, 14, 15, 16, 18, 19};
        var rep = CanaryMetricComparator.compareLowerIsBetter(base, canary, 1.15, 1.96);
        assertEquals(CanaryMetricComparator.Verdict.PROMOTE, rep.verdict());
    }

    @Test
    void rollsBackDegradedCanaryExceedingP95AndRankShift() {
        double[] base = {10, 11, 12, 13, 14, 15, 16, 17, 18, 20};
        double[] canary = {25, 28, 30, 32, 35, 38, 40, 42, 45, 50};
        var rep = CanaryMetricComparator.compareLowerIsBetter(base, canary, 1.15, 1.96);
        assertEquals(CanaryMetricComparator.Verdict.ROLLBACK, rep.verdict());
        assertTrue(rep.regressionRatio() > 2.0);
        assertTrue(rep.zScore() > 3.0);
    }

    @Test
    void rejectsInsufficientSamples() {
        assertThrows(IllegalArgumentException.class,
                () -> CanaryMetricComparator.compareLowerIsBetter(new double[]{1}, new double[]{1, 2}, 1.2, 1.96));
    }
}

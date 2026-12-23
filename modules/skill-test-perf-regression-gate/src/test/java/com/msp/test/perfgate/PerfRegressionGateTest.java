package com.msp.test.perfgate;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PerfRegressionGateTest {

    @Test
    void passesWhenCandidateP95IsWithinThreshold() {
        double[] base = {10, 12, 11, 13, 14, 15, 16, 17, 18, 20};
        double[] cand = {10, 11, 12, 13, 14, 15, 16, 17, 18, 21};
        var res = PerfRegressionGate.evaluateP95(base, cand, 0.10);
        assertTrue(res.passed());
        assertEquals(20.0, res.baselineP95(), 1e-9);
        assertEquals(21.0, res.candidateP95(), 1e-9);
    }

    @Test
    void failsWhenCandidateP95RegressesBeyondBudget() {
        double[] base = {10, 10, 10, 10, 10, 10, 10, 10, 10, 10};
        double[] cand = {10, 10, 10, 10, 10, 10, 10, 10, 10, 15};
        var res = PerfRegressionGate.evaluateP95(base, cand, 0.20);
        assertFalse(res.passed());
        assertEquals(0.50, res.regressionRatio(), 1e-9);
    }

    @Test
    void rejectsEmptySamplesOrNegativeThreshold() {
        assertThrows(IllegalArgumentException.class, () -> PerfRegressionGate.evaluateP95(new double[0], new double[]{1}, 0.1));
        assertThrows(IllegalArgumentException.class, () -> PerfRegressionGate.evaluateP95(new double[]{1}, new double[]{1}, -0.1));
    }
}

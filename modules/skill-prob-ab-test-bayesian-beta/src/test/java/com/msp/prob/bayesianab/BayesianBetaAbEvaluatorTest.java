package com.msp.prob.bayesianab;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class BayesianBetaAbEvaluatorTest {

    @Test
    void stronglyFavorsSuperiorTreatmentWithLowExpectedLoss() {
        var res = BayesianBetaAbEvaluator.evaluate(100, 1000, 160, 1000);
        assertTrue(res.probTreatmentBeatsControl() > 0.99);
        assertTrue(res.expectedLossChoosingTreatment() < 0.001);
        assertTrue(res.expectedLossChoosingControl() > 0.05);
    }

    @Test
    void symmetricCountsYieldAroundFiftyPercentWinRate() {
        var res = BayesianBetaAbEvaluator.evaluate(50, 500, 50, 500);
        assertEquals(0.5, res.probTreatmentBeatsControl(), 0.03);
    }

    @Test
    void rejectsInvalidCountsOrPriors() {
        assertThrows(IllegalArgumentException.class, () -> BayesianBetaAbEvaluator.evaluate(20, 10, 5, 10));
        assertThrows(IllegalArgumentException.class, () -> BayesianBetaAbEvaluator.evaluate(5, 10, 5, 10, 0.0, 1.0, 1000, 1L));
    }
}

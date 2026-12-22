package com.msp.fin.varcalc;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ValueAtRiskCalculatorTest {

    @Test
    void computesHistoricalCvarAndParametricVarAt95And99() {
        double[] returns = {-0.05, -0.03, -0.02, -0.01, 0.0, 0.005, 0.01, 0.012, 0.015, 0.02,
                -0.015, 0.008, 0.004, -0.006, 0.011, 0.003, -0.008, 0.007, 0.009, 0.01};
        var r95 = ValueAtRiskCalculator.compute(1_000_000.0, returns, ValueAtRiskCalculator.ConfidenceLevel.CL_95);
        var r99 = ValueAtRiskCalculator.compute(1_000_000.0, returns, ValueAtRiskCalculator.ConfidenceLevel.CL_99);

        assertTrue(r95.historicalVarAmount() > 0);
        assertTrue(r95.conditionalVarAmount() >= r95.historicalVarAmount());
        assertTrue(r99.parametricVarAmount() > r95.parametricVarAmount());
    }

    @Test
    void handlesAllPositiveReturnsWithZeroHistoricalLoss() {
        double[] pos = {0.01, 0.02, 0.015, 0.01, 0.03};
        var r = ValueAtRiskCalculator.compute(100_000.0, pos, ValueAtRiskCalculator.ConfidenceLevel.CL_95);
        assertEquals(0.0, r.historicalVarAmount(), 1e-9);
    }

    @Test
    void rejectsInvalidPortfolioOrShortSeries() {
        assertThrows(IllegalArgumentException.class,
                () -> ValueAtRiskCalculator.compute(0.0, new double[]{0, 0, 0, 0, 0}, ValueAtRiskCalculator.ConfidenceLevel.CL_95));
        assertThrows(IllegalArgumentException.class,
                () -> ValueAtRiskCalculator.compute(1000.0, new double[]{0.01, -0.01}, ValueAtRiskCalculator.ConfidenceLevel.CL_95));
    }
}

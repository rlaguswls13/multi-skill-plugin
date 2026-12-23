package com.msp.fin.finratio;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FinancialRatioAnalyzerTest {

    @Test
    void computesStandardLiquidityLeverageAndProfitabilityRatios() {
        var r = FinancialRatioAnalyzer.analyze(
                new FinancialRatioAnalyzer.Statements(200, 100, 50, 100, 500, 75));
        assertEquals(2.0, r.currentRatio(), 1e-9);
        assertEquals(0.5, r.debtToEquity(), 1e-9);
        assertEquals(0.75, r.roe(), 1e-9);
        assertEquals(0.15, r.netProfitMargin(), 1e-9);
    }

    @Test
    void returnsNaNOnZeroDenominator() {
        var r = FinancialRatioAnalyzer.analyze(new FinancialRatioAnalyzer.Statements(100, 0, 0, 0, 0, 0));
        assertTrue(Double.isNaN(r.currentRatio()));
        assertTrue(Double.isNaN(r.debtToEquity()));
        assertTrue(Double.isNaN(r.netProfitMargin()));
    }

    @Test
    void supportsNegativeNetIncome() {
        var r = FinancialRatioAnalyzer.analyze(new FinancialRatioAnalyzer.Statements(100, 100, 100, 200, 100, -20));
        assertEquals(-0.2, r.netProfitMargin(), 1e-9);
    }
}

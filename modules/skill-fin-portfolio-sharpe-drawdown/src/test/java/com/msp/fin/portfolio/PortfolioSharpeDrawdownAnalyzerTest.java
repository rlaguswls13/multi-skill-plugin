package com.msp.fin.portfolio;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PortfolioSharpeDrawdownAnalyzerTest {

    @Test
    void computesCumulativeReturnSharpeAndDrawdown() {
        double[] returns = {0.02, 0.03, -0.05, 0.04, 0.02};
        var rep = PortfolioSharpeDrawdownAnalyzer.analyzeReturns(returns, 0.03, 252);
        assertTrue(rep.cumulativeReturn() > 0.05);
        assertTrue(rep.annualizedSharpe() > 0.0);
        assertEquals(0.05, rep.maxDrawdown(), 0.001);
        assertEquals(2, rep.mddTroughIndex());
    }

    @Test
    void computesExactMaxDrawdownFromNavCurve() {
        double mdd = PortfolioSharpeDrawdownAnalyzer.maxDrawdownFromNav(new double[]{100, 120, 90, 110});
        assertEquals(0.25, mdd, 1e-9);
    }

    @Test
    void rejectsInsufficientData() {
        assertThrows(IllegalArgumentException.class,
                () -> PortfolioSharpeDrawdownAnalyzer.analyzeReturns(new double[]{0.01}, 0.0, 252));
    }
}

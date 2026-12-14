package com.msp.prob.pearson;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class OnlinePearsonCovarianceTest {

    @Test
    void computesPerfectPositiveAndNegativeCorrelation() {
        var pos = new OnlinePearsonCovariance();
        for (int i = 1; i <= 10; i++) pos.add(i, 2.0 * i + 5.0);
        assertEquals(1.0, pos.pearsonCorrelation(), 1e-9);
        assertTrue(pos.sampleCovariance() > 0);

        var neg = new OnlinePearsonCovariance();
        for (int i = 1; i <= 10; i++) neg.add(i, -3.0 * i + 100.0);
        assertEquals(-1.0, neg.pearsonCorrelation(), 1e-9);
    }

    @Test
    void returnsZeroForInsufficientOrConstantData() {
        var c = new OnlinePearsonCovariance();
        assertEquals(0.0, c.pearsonCorrelation());
        c.add(1.0, 5.0);
        c.add(2.0, 5.0);
        assertEquals(0.0, c.pearsonCorrelation());
    }

    @Test
    void rejectsNonFiniteInputs() {
        var c = new OnlinePearsonCovariance();
        assertThrows(IllegalArgumentException.class, () -> c.add(Double.NaN, 1.0));
    }
}

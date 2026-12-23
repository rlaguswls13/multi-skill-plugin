package com.msp.prob.divergence;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class KlJsDivergenceCalcTest {

    @Test
    void zeroDivergenceForIdenticalDistributions() {
        double[] p = {0.2, 0.5, 0.3};
        assertEquals(0.0, KlJsDivergenceCalc.klDivergenceNats(p, p), 1e-12);
        assertEquals(0.0, KlJsDivergenceCalc.jsDivergenceBits(p, p), 1e-12);
    }

    @Test
    void jsDivergenceIsSymmetricAndBoundedByOneBit() {
        double[] p = {1.0, 0.0};
        double[] q = {0.0, 1.0};
        assertEquals(1.0, KlJsDivergenceCalc.jsDivergenceBits(p, q), 1e-9);
        assertEquals(KlJsDivergenceCalc.jsDistanceBits(p, q), KlJsDivergenceCalc.jsDistanceBits(q, p), 1e-12);
    }

    @Test
    void rejectsLengthMismatchOrNegativeValues() {
        assertThrows(IllegalArgumentException.class,
                () -> KlJsDivergenceCalc.klDivergenceNats(new double[]{0.5, 0.5}, new double[]{1.0}));
        assertThrows(IllegalArgumentException.class,
                () -> KlJsDivergenceCalc.normalize(new double[]{-1.0, 2.0}));
    }
}

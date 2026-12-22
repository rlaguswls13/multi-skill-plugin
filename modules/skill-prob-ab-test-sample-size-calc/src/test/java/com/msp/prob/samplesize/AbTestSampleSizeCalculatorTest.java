package com.msp.prob.samplesize;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AbTestSampleSizeCalculatorTest {

    @Test
    void computesStandardProportionSampleSize() {
        // 10% baseline, +2% absolute MDE, alpha=0.05, power=0.80 -> ~3842 per group
        long n = AbTestSampleSizeCalculator.forProportions(0.10, 0.02, 0.05, 0.80);
        assertTrue(n >= 3700 && n <= 4000, "Unexpected n=" + n);
    }

    @Test
    void computesContinuousMeanSampleSizeAndInverseNormalCdf() {
        assertEquals(1.96, AbTestSampleSizeCalculator.inverseNormalCdf(0.975), 0.002);
        long n = AbTestSampleSizeCalculator.forMeans(10.0, 2.0, 0.05, 0.80);
        assertTrue(n >= 380 && n <= 405, "Unexpected n=" + n);
    }

    @Test
    void rejectsInvalidParameters() {
        assertThrows(IllegalArgumentException.class,
                () -> AbTestSampleSizeCalculator.forProportions(0.0, 0.05, 0.05, 0.8));
        assertThrows(IllegalArgumentException.class,
                () -> AbTestSampleSizeCalculator.forMeans(-1.0, 1.0, 0.05, 0.8));
    }
}

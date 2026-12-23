package com.msp.prob.wasserstein;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class Wasserstein1dDistanceCalcTest {

    @Test
    void computesExactShiftDistance() {
        double[] a = {1.0, 2.0, 3.0};
        double[] b = {4.0, 5.0, 6.0};
        assertEquals(3.0, Wasserstein1dDistanceCalc.distance(a, b), 1e-9);
    }

    @Test
    void computesZeroForIdenticalPermutedSamplesAndSupportsDifferentLengths() {
        assertEquals(0.0, Wasserstein1dDistanceCalc.distance(new double[]{3, 1, 2}, new double[]{1, 2, 3}), 1e-9);
        assertEquals(0.5, Wasserstein1dDistanceCalc.distance(new double[]{0, 1, 3}, new double[]{5, 6, 8}) / 10.0, 1e-9);
        assertTrue(Wasserstein1dDistanceCalc.distance(new double[]{0, 1}, new double[]{0, 1, 2}) > 0.0);
    }

    @Test
    void rejectsEmptySample() {
        assertThrows(IllegalArgumentException.class,
                () -> Wasserstein1dDistanceCalc.distance(new double[0], new double[]{1.0}));
    }
}

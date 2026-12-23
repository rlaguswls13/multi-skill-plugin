package com.msp.math.dtw;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DynamicTimeWarpingDistanceTest {

    @Test
    void identicalAndStretchedSeriesHaveZeroDistance() {
        double[] a = {1, 2, 3};
        double[] b = {1, 1, 2, 3, 3};
        assertEquals(0.0, DynamicTimeWarpingDistance.distance(a, a), 1e-9);
        assertEquals(0.0, DynamicTimeWarpingDistance.distance(a, b), 1e-9);
    }

    @Test
    void shiftedSeriesGivesExpectedCost() {
        double[] a = {1, 2, 3};
        double[] b = {2, 3, 4};
        assertEquals(2.0, DynamicTimeWarpingDistance.distance(a, b), 1e-9);
    }

    @Test
    void handlesEmptySeriesAndBandConstraint() {
        assertEquals(0.0, DynamicTimeWarpingDistance.distance(new double[0], new double[0]), 1e-9);
        assertTrue(Double.isInfinite(DynamicTimeWarpingDistance.distance(new double[]{1}, new double[0])));
        assertEquals(0.0, DynamicTimeWarpingDistance.distanceWithBand(new double[]{1, 2, 3}, new double[]{1, 2, 3}, 0), 1e-9);
    }
}

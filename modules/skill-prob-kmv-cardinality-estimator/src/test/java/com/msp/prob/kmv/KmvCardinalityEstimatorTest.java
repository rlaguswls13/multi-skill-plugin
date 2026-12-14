package com.msp.prob.kmv;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class KmvCardinalityEstimatorTest {

    @Test
    void returnsExactCountBelowK() {
        var kmv = new KmvCardinalityEstimator(128);
        for (int i = 0; i < 50; i++) {
            kmv.offer("item-" + i);
            kmv.offer("item-" + i);
        }
        assertEquals(50.0, kmv.estimate(), 1e-9);
    }

    @Test
    void estimatesLargeStreamWithinErrorBound() {
        var kmv = new KmvCardinalityEstimator(1024);
        for (int i = 0; i < 10_000; i++) {
            kmv.offer("k-" + i);
        }
        double est = kmv.estimate();
        assertTrue(Math.abs(est - 10_000.0) / 10_000.0 < 0.08, "KMV est=" + est);
    }

    @Test
    void mergesDisjointAndOverlappingEstimators() {
        var a = new KmvCardinalityEstimator(512);
        var b = new KmvCardinalityEstimator(512);
        for (int i = 0; i < 3000; i++) a.offer("x-" + i);
        for (int i = 2000; i < 5000; i++) b.offer("x-" + i);

        double est = a.merge(b).estimate();
        assertTrue(Math.abs(est - 5000.0) / 5000.0 < 0.10, "Merged KMV est=" + est);
    }

    @Test
    void handlesEmptyEstimator() {
        var kmv = new KmvCardinalityEstimator(64);
        assertEquals(0.0, kmv.estimate(), 1e-9);
    }

    @Test
    void rejectsSmallK() {
        assertThrows(IllegalArgumentException.class, () -> new KmvCardinalityEstimator(4));
    }
}

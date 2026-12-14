package com.msp.prob.p2quantile;

import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class P2QuantileEstimatorTest {

    @Test
    void estimatesMedianAccuratelyOnUniformStream() {
        var p50 = new P2QuantileEstimator(0.5);
        Random rng = new Random(42L);
        for (int i = 0; i < 10_000; i++) {
            p50.add(rng.nextDouble() * 100.0);
        }
        assertEquals(10_000L, p50.count());
        assertEquals(50.0, p50.estimate(), 3.0);
    }

    @Test
    void estimatesP95AccuratelyOnUniformStream() {
        var p95 = new P2QuantileEstimator(0.95);
        Random rng = new Random(77L);
        for (int i = 0; i < 10_000; i++) {
            p95.add(rng.nextDouble() * 100.0);
        }
        assertEquals(95.0, p95.estimate(), 3.0);
    }

    @Test
    void handlesSmallSampleCountsUnderFive() {
        var p50 = new P2QuantileEstimator(0.5);
        p50.add(30.0);
        p50.add(10.0);
        p50.add(20.0);
        assertEquals(20.0, p50.estimate(), 1e-9);
    }

    @Test
    void rejectsEmptyEstimateAndNaN() {
        var p50 = new P2QuantileEstimator(0.5);
        assertThrows(IllegalStateException.class, p50::estimate);
        assertThrows(IllegalArgumentException.class, () -> p50.add(Double.NaN));
    }

    @Test
    void rejectsInvalidQuantileBounds() {
        assertThrows(IllegalArgumentException.class, () -> new P2QuantileEstimator(0.0));
        assertThrows(IllegalArgumentException.class, () -> new P2QuantileEstimator(1.0));
    }
}

package com.msp.obs.goldensignals;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class GoldenSignalsAggregatorTest {

    @Test
    void computesLatencyPercentilesAndErrorRate() {
        var agg = new GoldenSignalsAggregator(200);
        for (int i = 1; i <= 100; i++) {
            agg.recordRequest(i, i % 10 == 0);
        }
        var snap = agg.snapshot();
        assertEquals(100L, snap.totalRequests());
        assertEquals(10L, snap.errorRequests());
        assertEquals(0.10, snap.errorRate(), 1e-9);
        assertEquals(50.0, snap.p50Millis(), 1e-9);
        assertEquals(95.0, snap.p95Millis(), 1e-9);
        assertEquals(99.0, snap.p99Millis(), 1e-9);
    }

    @Test
    void tracksCurrentAndPeakSaturation() {
        var agg = new GoldenSignalsAggregator(50);
        agg.recordSaturation(0.45);
        agg.recordSaturation(0.92);
        agg.recordSaturation(0.60);
        var snap = agg.snapshot();
        assertEquals(0.60, snap.currentSaturation(), 1e-9);
        assertEquals(0.92, snap.peakSaturation(), 1e-9);
    }

    @Test
    void handlesRingBufferWrapAround() {
        var agg = new GoldenSignalsAggregator(10);
        for (int i = 0; i < 20; i++) {
            agg.recordRequest(i < 10 ? 1000.0 : 5.0, false);
        }
        var snap = agg.snapshot();
        assertEquals(20L, snap.totalRequests());
        assertEquals(5.0, snap.p99Millis(), 1e-9);
    }

    @Test
    void returnsZeroesWhenEmpty() {
        var snap = new GoldenSignalsAggregator(10).snapshot();
        assertEquals(0L, snap.totalRequests());
        assertEquals(0.0, snap.p50Millis(), 1e-9);
    }

    @Test
    void rejectsInvalidCapacityOrNegativeInputs() {
        assertThrows(IllegalArgumentException.class, () -> new GoldenSignalsAggregator(5));
        var agg = new GoldenSignalsAggregator(10);
        assertThrows(IllegalArgumentException.class, () -> agg.recordRequest(-1, false));
        assertThrows(IllegalArgumentException.class, () -> agg.recordSaturation(-0.1));
    }
}

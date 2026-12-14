package com.msp.sys.procmetrics;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ProcessCpuMemSamplerTest {

    @Test
    void capturesValidProcessAndMemoryMetrics() {
        var snap = ProcessCpuMemSampler.sample();
        assertTrue(snap.pid() > 0);
        assertTrue(snap.availableProcessors() >= 1);
        assertTrue(snap.heapUsedBytes() > 0);
        assertTrue(snap.heapCommittedBytes() >= snap.heapUsedBytes());
        assertTrue(snap.nonHeapUsedBytes() > 0);
    }

    @Test
    void computesHeapUtilizationRatioWithinBounds() {
        var snap = new ProcessCpuMemSampler.ResourceSnapshot(1, 4, 0.2, 250, 500, 1000, 100);
        assertEquals(0.25, snap.heapUtilizationRatio(), 1e-9);
    }

    @Test
    void returnsZeroRatioWhenHeapMaxUndefined() {
        var snap = new ProcessCpuMemSampler.ResourceSnapshot(1, 4, 0.0, 100, 100, -1, 50);
        assertEquals(0.0, snap.heapUtilizationRatio(), 1e-9);
    }
}

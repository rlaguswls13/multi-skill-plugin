package com.msp.sys.gcmonitor;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class JvmGcPauseMonitorTest {

    @Test
    void readsLiveJvmGarbageCollectorStats() {
        var stats = JvmGcPauseMonitor.currentStats();
        assertFalse(stats.isEmpty());
    }

    @Test
    void computesIncrementalDeltasBetweenSnapshots() {
        var monitor = new JvmGcPauseMonitor();
        var d1 = monitor.computeDelta(Map.of("G1 Young", new JvmGcPauseMonitor.GcStat("G1 Young", 5, 40)));
        assertEquals(5, d1.deltaCollections());
        assertEquals(40, d1.deltaTimeMillis());

        var d2 = monitor.computeDelta(Map.of("G1 Young", new JvmGcPauseMonitor.GcStat("G1 Young", 8, 65)));
        assertEquals(3, d2.deltaCollections());
        assertEquals(25, d2.deltaTimeMillis());
    }

    @Test
    void pollDeltaSucceedsRepeatedly() {
        var monitor = new JvmGcPauseMonitor();
        var d1 = monitor.pollDelta();
        var d2 = monitor.pollDelta();
        assertTrue(d1.deltaCollections() >= 0);
        assertTrue(d2.deltaCollections() >= 0);
    }
}

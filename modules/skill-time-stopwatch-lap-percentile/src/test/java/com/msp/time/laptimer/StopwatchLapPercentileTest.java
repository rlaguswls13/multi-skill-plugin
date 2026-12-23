package com.msp.time.laptimer;

import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;

class StopwatchLapPercentileTest {

    @Test
    void computesExactLapSummaryAndPercentiles() {
        AtomicLong clock = new AtomicLong(0L);
        var sw = new StopwatchLapPercentile(clock::get);
        for (int i = 1; i <= 10; i++) {
            clock.addAndGet(i * 1_000_000L);
            sw.lap("step-" + i);
        }
        var stats = sw.summary();
        assertEquals(10, stats.count());
        assertEquals(1_000_000L, stats.minNanos());
        assertEquals(10_000_000L, stats.maxNanos());
        assertEquals(5_500_000.0, stats.meanNanos(), 1e-6);
        assertEquals(5_000_000L, stats.p50Nanos());
        assertEquals(10_000_000L, stats.p95Nanos());
    }

    @Test
    void handlesEmptyStopwatch() {
        var sw = new StopwatchLapPercentile(() -> 0L);
        assertEquals(0, sw.summary().count());
        assertEquals(0, sw.summary().totalNanos());
    }

    @Test
    void autoGeneratesLabelWhenNull() {
        var sw = new StopwatchLapPercentile(() -> 100L);
        assertEquals("lap-1", sw.lap(null).label());
    }
}

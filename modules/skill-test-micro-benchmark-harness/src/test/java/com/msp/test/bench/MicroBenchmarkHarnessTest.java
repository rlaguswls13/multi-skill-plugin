package com.msp.test.bench;

import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class MicroBenchmarkHarnessTest {

    @Test
    void executesWarmupAndMeasuredIterationsAndComputesStats() {
        AtomicInteger calls = new AtomicInteger();
        var res = MicroBenchmarkHarness.measure("sum-op", 10, 50, () -> calls.incrementAndGet() * 2);
        assertEquals(60, calls.get());
        assertEquals("sum-op", res.name());
        assertEquals(50, res.measuredIterations());
        assertTrue(res.minNanos() <= res.medianNanos());
        assertTrue(res.medianNanos() <= res.p95Nanos());
        assertTrue(res.opsPerSecond() > 0.0);
    }

    @Test
    void supportsExplicitBlackholeConsume() {
        assertDoesNotThrow(() -> MicroBenchmarkHarness.consume("payload"));
    }

    @Test
    void rejectsInvalidIterationCounts() {
        assertThrows(IllegalArgumentException.class, () -> MicroBenchmarkHarness.measure("bad", -1, 10, () -> 1));
        assertThrows(IllegalArgumentException.class, () -> MicroBenchmarkHarness.measure("bad", 0, 0, () -> 1));
    }
}

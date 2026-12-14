package com.msp.test.loadgen;

import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;

class OpenLoopLoadGeneratorTest {

    @Test
    void capturesCoordinatedOmissionQueueingDelay() {
        // Inter-arrival = 10ms, but each request takes 20ms -> queue builds up!
        AtomicLong clock = new AtomicLong(0);
        var report = OpenLoopLoadGenerator.run(5, 10_000_000L, clock::get,
                () -> clock.addAndGet(20_000_000L));
        assertEquals(5, report.totalRequests());
        assertEquals(0, report.errors());
        assertEquals(20_000_000L, report.p50ServiceNanos());
        // Last request scheduled at 40ms, ends at 100ms -> corrected latency = 60ms
        assertEquals(60_000_000L, report.p99CorrectedResponseNanos());
        assertTrue(report.p99CorrectedResponseNanos() > report.p99ServiceNanos());
    }

    @Test
    void countsErrorsWithoutAbortingRun() {
        AtomicLong clock = new AtomicLong(0);
        AtomicLong seq = new AtomicLong(0);
        var report = OpenLoopLoadGenerator.run(4, 1_000_000L, clock::get, () -> {
            clock.addAndGet(500_000L);
            if (seq.incrementAndGet() % 2 == 0) throw new RuntimeException("boom");
        });
        assertEquals(2, report.errors());
        assertEquals(4, report.totalRequests());
    }

    @Test
    void rejectsNonPositiveParams() {
        assertThrows(IllegalArgumentException.class, () -> OpenLoopLoadGenerator.run(0, 100, System::nanoTime, () -> {}));
        assertThrows(IllegalArgumentException.class, () -> OpenLoopLoadGenerator.run(5, 0, System::nanoTime, () -> {}));
    }
}

package com.msp.test.stress;

import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class ConcurrencyStressRunnerTest {

    @Test
    void runsBarrierSynchronizedThreadsAndCompletesAllIterations() {
        AtomicInteger counter = new AtomicInteger();
        var report = ConcurrencyStressRunner.run(4, 50, 5000, idx -> counter.incrementAndGet());
        assertTrue(report.succeeded());
        assertEquals(200, counter.get());
        assertEquals(200, report.totalCompleted());
    }

    @Test
    void capturesExceptionsThrownByWorkerThreads() {
        var report = ConcurrencyStressRunner.run(2, 10, 5000, idx -> {
            if (idx == 5) throw new IllegalStateException("race detected");
        });
        assertFalse(report.succeeded());
        assertEquals(1, report.failures().size());
        assertEquals("race detected", report.failures().get(0).getMessage());
    }

    @Test
    void rejectsInvalidParameters() {
        assertThrows(IllegalArgumentException.class, () -> ConcurrencyStressRunner.run(0, 1, 100, i -> {}));
        assertThrows(IllegalArgumentException.class, () -> ConcurrencyStressRunner.run(1, 0, 100, i -> {}));
    }
}

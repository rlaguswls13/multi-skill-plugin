package com.msp.conc.ratelimexec;

import org.junit.jupiter.api.Test;

import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;

class RateLimitedExecutorServiceTest {

    @Test
    void enforcesBurstAndRefillsDeterministically() throws Exception {
        AtomicLong clock = new AtomicLong(0L);
        try (var exec = new RateLimitedExecutorService(Executors.newVirtualThreadPerTaskExecutor(), 10.0, 2.0, clock::get)) {
            assertEquals("a", exec.trySubmit(() -> "a").get());
            assertEquals("b", exec.trySubmit(() -> "b").get());
            assertTrue(exec.trySubmit(() -> "c").isCompletedExceptionally());
            assertEquals(2, exec.acceptedCount());
            assertEquals(1, exec.rejectedCount());

            clock.addAndGet(200_000_000L); // +0.2s => +2 permits
            assertEquals("d", exec.trySubmit(() -> "d").get());
        }
    }

    @Test
    void propagatesTaskException() {
        AtomicLong clock = new AtomicLong(0L);
        try (var exec = new RateLimitedExecutorService(Executors.newVirtualThreadPerTaskExecutor(), 5.0, 1.0, clock::get)) {
            var f = exec.trySubmit(() -> { throw new RuntimeException("boom"); });
            assertThrows(Exception.class, f::get);
        }
    }

    @Test
    void rejectsInvalidConfig() {
        assertThrows(IllegalArgumentException.class,
                () -> new RateLimitedExecutorService(Executors.newSingleThreadExecutor(), 0, 1, System::nanoTime));
    }
}

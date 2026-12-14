package com.msp.msg.competing;

import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class CompetingConsumersPoolTest {

    @Test
    void processesMessagesConcurrentlyAcrossWorkers() throws InterruptedException {
        AtomicInteger processed = new AtomicInteger();
        try (var pool = new CompetingConsumersPool<String>(3, 64, 2, msg -> processed.incrementAndGet())) {
            for (int i = 0; i < 20; i++) {
                assertTrue(pool.submit("msg-" + i));
            }
            assertTrue(pool.awaitIdle(3000));
            assertEquals(20, processed.get());
            assertEquals(20L, pool.stats().succeeded());
            assertTrue(pool.deadLetters().isEmpty());
        }
    }

    @Test
    void retriesTransientFailuresAndSucceeds() throws InterruptedException {
        Map<String, AtomicInteger> attempts = new ConcurrentHashMap<>();
        try (var pool = new CompetingConsumersPool<String>(2, 16, 3, msg -> {
            int n = attempts.computeIfAbsent(msg, k -> new AtomicInteger()).incrementAndGet();
            if (n < 2) throw new IllegalStateException("transient");
        })) {
            pool.submit("job-1");
            assertTrue(pool.awaitIdle(3000));
            assertEquals(1L, pool.stats().succeeded());
            assertEquals(1L, pool.stats().retried());
            assertTrue(pool.deadLetters().isEmpty());
        }
    }

    @Test
    void routesExhaustedFailuresToDeadLetters() throws InterruptedException {
        try (var pool = new CompetingConsumersPool<String>(2, 16, 2, msg -> {
            throw new IllegalArgumentException("poison");
        })) {
            pool.submit("bad-1");
            assertTrue(pool.awaitIdle(3000));
            assertEquals(0L, pool.stats().succeeded());
            assertEquals(1, pool.deadLetters().size());
            assertEquals("bad-1", pool.deadLetters().get(0).payload());
            assertEquals(2, pool.deadLetters().get(0).attempts());
            assertEquals("poison", pool.deadLetters().get(0).lastError());
        }
    }

    @Test
    void rejectsInvalidConfiguration() {
        assertThrows(IllegalArgumentException.class, () -> new CompetingConsumersPool<String>(0, 10, 1, s -> {}));
        assertThrows(IllegalArgumentException.class, () -> new CompetingConsumersPool<String>(1, 0, 1, s -> {}));
        assertThrows(IllegalArgumentException.class, () -> new CompetingConsumersPool<String>(1, 10, 0, s -> {}));
    }
}

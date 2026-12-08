package com.msp.msg.idempotentconsumer;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class IdempotentConsumerStoreTest {

    private static final class MutableClock extends Clock {
        private final AtomicReference<Instant> current;

        MutableClock(Instant initial) {
            this.current = new AtomicReference<>(initial);
        }

        void advance(Duration delta) {
            current.updateAndGet(t -> t.plus(delta));
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return current.get();
        }
    }

    @Test
    void suppressesDuplicatesAndTracksMetrics() {
        MutableClock clock = new MutableClock(Instant.parse("2026-06-15T00:00:00Z"));
        IdempotentConsumerStore store = new IdempotentConsumerStore(Duration.ofMinutes(5), clock);
        AtomicInteger executions = new AtomicInteger();

        assertTrue(store.tryProcess("msg-1", executions::incrementAndGet));
        assertFalse(store.tryProcess("msg-1", executions::incrementAndGet));
        assertFalse(store.tryProcess("msg-1", executions::incrementAndGet));

        assertEquals(1, executions.get());
        assertTrue(store.isProcessed("msg-1"));
        IdempotencyMetrics m = store.metrics();
        assertEquals(1, m.processedCount());
        assertEquals(2, m.duplicateCount());
        assertEquals(0, m.failedCount());
        assertEquals(1, m.activeKeyCount());
    }

    @Test
    void allowsReprocessingAfterTtlExpiration() {
        MutableClock clock = new MutableClock(Instant.parse("2026-06-15T00:00:00Z"));
        IdempotentConsumerStore store = new IdempotentConsumerStore(Duration.ofSeconds(30), clock);
        AtomicInteger executions = new AtomicInteger();

        assertTrue(store.tryProcess("msg-ttl", executions::incrementAndGet));
        clock.advance(Duration.ofSeconds(29));
        assertFalse(store.tryProcess("msg-ttl", executions::incrementAndGet));

        clock.advance(Duration.ofSeconds(1)); // now at T+30s -> expired
        assertTrue(store.tryProcess("msg-ttl", executions::incrementAndGet));

        assertEquals(2, executions.get());
        assertEquals(1, store.metrics().expiredCount());
    }

    @Test
    void rollsBackOnExceptionSoRetrySucceeds() {
        IdempotentConsumerStore store = new IdempotentConsumerStore(Duration.ofMinutes(1));

        assertThrows(IllegalStateException.class, () -> store.tryProcess("msg-retry", () -> {
            throw new IllegalStateException("transient DB error");
        }));

        assertFalse(store.isProcessed("msg-retry"));
        assertEquals(1, store.metrics().failedCount());

        ProcessOutcome<String> retry = store.tryCompute("msg-retry", () -> "OK");
        assertTrue(retry.executed());
        assertFalse(retry.duplicate());
        assertEquals("OK", retry.result());
        assertEquals(1, store.metrics().processedCount());
    }

    @Test
    void concurrentCallersExecuteActionStrictlyOnce() throws Exception {
        IdempotentConsumerStore store = new IdempotentConsumerStore(Duration.ofMinutes(10));
        int threads = 16;
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger executedCount = new AtomicInteger();

        try (ExecutorService pool = Executors.newFixedThreadPool(threads)) {
            List<Callable<Boolean>> tasks = new ArrayList<>();
            for (int i = 0; i < threads; i++) {
                tasks.add(() -> {
                    ready.countDown();
                    start.await();
                    return store.tryProcess("hot-msg", executedCount::incrementAndGet);
                });
            }
            List<Future<Boolean>> futures = new ArrayList<>();
            for (Callable<Boolean> t : tasks) {
                futures.add(pool.submit(t));
            }
            ready.await();
            start.countDown();

            int trueResults = 0;
            for (Future<Boolean> f : futures) {
                if (f.get()) {
                    trueResults++;
                }
            }
            assertEquals(1, trueResults);
            assertEquals(1, executedCount.get());
            assertEquals(threads - 1, store.metrics().duplicateCount());
        }
    }

    @Test
    void evictExpiredCleansUpOldEntries() {
        MutableClock clock = new MutableClock(Instant.parse("2026-06-15T00:00:00Z"));
        IdempotentConsumerStore store = new IdempotentConsumerStore(Duration.ofSeconds(10), clock);

        store.tryProcess("m1", () -> {});
        store.tryProcess("m2", () -> {});
        clock.advance(Duration.ofSeconds(6));
        store.tryProcess("m3", () -> {});

        clock.advance(Duration.ofSeconds(5)); // m1, m2 expired (T+11), m3 alive (expires T+16)
        int evicted = store.evictExpired();
        assertEquals(2, evicted);
        assertEquals(1, store.metrics().activeKeyCount());
        assertTrue(store.isProcessed("m3"));
    }

    @Test
    void rejectsInvalidArguments() {
        assertThrows(IllegalArgumentException.class, () -> new IdempotentConsumerStore(Duration.ZERO));
        assertThrows(IllegalArgumentException.class, () -> new IdempotentConsumerStore(Duration.ofSeconds(-5)));

        IdempotentConsumerStore store = new IdempotentConsumerStore(Duration.ofSeconds(10));
        assertThrows(IllegalArgumentException.class, () -> store.tryProcess("  ", () -> {}));
        assertThrows(NullPointerException.class, () -> store.tryProcess("m1", (Runnable) null));
    }
}

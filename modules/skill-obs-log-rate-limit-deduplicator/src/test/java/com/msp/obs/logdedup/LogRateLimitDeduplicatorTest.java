package com.msp.obs.logdedup;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;

class LogRateLimitDeduplicatorTest {

    @Test
    void shouldAllowBurstThenSuppressDuplicatesWithinWindow() {
        AtomicLong now = new AtomicLong(1_000L);
        LogRateLimitDeduplicator dedup = new LogRateLimitDeduplicator(
                LogRateLimitConfig.of(10_000L, 2), now::get);

        assertTrue(dedup.evaluate("db.timeout").shouldEmit());
        assertTrue(dedup.evaluate("db.timeout").shouldEmit());
        assertFalse(dedup.evaluate("db.timeout").shouldEmit());
        assertFalse(dedup.evaluate("db.timeout").shouldEmit());

        assertEquals(2L, dedup.totalEmitted());
        assertEquals(2L, dedup.totalSuppressed());
    }

    @Test
    void shouldEmitSuppressedCountSummaryOnNextWindow() {
        AtomicLong now = new AtomicLong(1_000L);
        LogRateLimitDeduplicator dedup = new LogRateLimitDeduplicator(
                LogRateLimitConfig.of(5_000L, 1), now::get);

        List<String> emittedLogs = new ArrayList<>();
        dedup.logIfAllowed("redis.err", "Redis connection refused", emittedLogs::add);
        for (int i = 0; i < 4; i++) {
            now.addAndGet(500L);
            dedup.logIfAllowed("redis.err", "Redis connection refused", emittedLogs::add);
        }
        assertEquals(1, emittedLogs.size());
        assertEquals("Redis connection refused", emittedLogs.get(0));

        // Advance past window boundary (1_000 + 5_000 = 6_000)
        now.set(6_000L);
        LogEmitDecision nextWindow = dedup.logIfAllowed("redis.err", "Redis connection refused", emittedLogs::add);
        assertTrue(nextWindow.shouldEmit());
        assertTrue(nextWindow.hasSuppressedSummary());
        assertEquals(4L, nextWindow.suppressedCountFromPreviousWindow());
        assertEquals(2, emittedLogs.size());
        assertEquals("Redis connection refused [suppressed 4 duplicate logs in previous window]", emittedLogs.get(1));
    }

    @Test
    void shouldTrackIndependentKeysSeparately() {
        AtomicLong now = new AtomicLong(500L);
        LogRateLimitDeduplicator dedup = new LogRateLimitDeduplicator(
                LogRateLimitConfig.of(60_000L, 1), now::get);

        assertTrue(dedup.evaluate("key-a").shouldEmit());
        assertFalse(dedup.evaluate("key-a").shouldEmit());
        assertTrue(dedup.evaluate("key-b").shouldEmit());
        assertFalse(dedup.evaluate("key-b").shouldEmit());
        assertEquals(2, dedup.trackedKeyCount());
    }

    @Test
    void shouldEvictOldestKeysWhenMaxTrackedKeysExceeded() {
        AtomicLong now = new AtomicLong(100L);
        LogRateLimitDeduplicator dedup = new LogRateLimitDeduplicator(
                LogRateLimitConfig.of(60_000L, 1, 2), now::get);

        assertTrue(dedup.evaluate("k1").shouldEmit());
        assertTrue(dedup.evaluate("k2").shouldEmit());
        assertTrue(dedup.evaluate("k3").shouldEmit()); // evicts LRU k1

        assertEquals(2, dedup.trackedKeyCount());
        // k1 was evicted, so evaluating k1 again should be allowed immediately
        assertTrue(dedup.evaluate("k1").shouldEmit());
    }

    @Test
    void shouldFlushSuppressedSummariesForExpiredWindows() {
        AtomicLong now = new AtomicLong(1_000L);
        LogRateLimitDeduplicator dedup = new LogRateLimitDeduplicator(
                LogRateLimitConfig.of(2_000L, 1), now::get);

        dedup.evaluate("err-1");
        dedup.evaluate("err-1");
        dedup.evaluate("err-1"); // 2 suppressed
        dedup.evaluate("err-2"); // 0 suppressed

        now.set(3_500L);
        Map<String, Long> summaries = new LinkedHashMap<>();
        int flushedCount = dedup.flushExpiredSuppressedSummaries(summaries::put);

        assertEquals(1, flushedCount);
        assertEquals(Map.of("err-1", 2L), summaries);
        assertEquals(0, dedup.trackedKeyCount());
    }

    @Test
    void shouldBeThreadSafeUnderConcurrentFloodAndValidateConfig() throws Exception {
        assertThrows(IllegalArgumentException.class, () -> LogRateLimitConfig.of(0, 1));
        assertThrows(IllegalArgumentException.class, () -> LogRateLimitConfig.of(1000, 0));

        AtomicLong now = new AtomicLong(1_000L);
        LogRateLimitDeduplicator dedup = new LogRateLimitDeduplicator(
                LogRateLimitConfig.of(60_000L, 5), now::get);
        assertThrows(IllegalArgumentException.class, () -> dedup.evaluate(""));

        int threads = 8;
        int callsPerThread = 50;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(threads);
        try {
            for (int t = 0; t < threads; t++) {
                pool.submit(() -> {
                    try {
                        start.await(5, TimeUnit.SECONDS);
                        for (int i = 0; i < callsPerThread; i++) {
                            dedup.evaluate("hot.error");
                        }
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    } finally {
                        done.countDown();
                    }
                });
            }
            start.countDown();
            assertTrue(done.await(5, TimeUnit.SECONDS));
        } finally {
            pool.shutdown();
            assertTrue(pool.awaitTermination(5, TimeUnit.SECONDS));
        }

        assertEquals(5L, dedup.totalEmitted());
        assertEquals((long) threads * callsPerThread - 5L, dedup.totalSuppressed());
    }
}

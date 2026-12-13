package com.msp.cache.refreshahead;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class RefreshAheadCacheTest {

    private static final class MutableClock extends Clock {
        private Instant current;

        MutableClock(Instant initial) {
            this.current = initial;
        }

        void advance(Duration delta) {
            this.current = this.current.plus(delta);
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
            return current;
        }
    }

    @Test
    void testFreshHitDoesNotTriggerRefreshBeforeWindow() {
        MutableClock clock = new MutableClock(Instant.parse("2026-01-01T00:00:00Z"));
        AtomicInteger loads = new AtomicInteger();
        List<Runnable> queued = new ArrayList<>();
        Executor manualExecutor = queued::add;

        try (RefreshAheadCache<String, String> cache = new RefreshAheadCache<>(
                16, Duration.ofSeconds(10), Duration.ofSeconds(3),
                k -> "v" + loads.incrementAndGet(), manualExecutor, clock)) {

            assertEquals(Optional.of("v1"), cache.get("k1")); // miss -> sync load
            assertEquals(1, loads.get());

            clock.advance(Duration.ofSeconds(6)); // age=6s < refreshAt=7s
            assertEquals(Optional.of("v1"), cache.get("k1"));
            assertTrue(queued.isEmpty());
            assertEquals(1L, cache.stats().hits());
            assertEquals(0L, cache.stats().refreshTriggers());
        }
    }

    @Test
    void testEnteringRefreshAheadWindowServesCachedImmediatelyAndRefreshesAsync() {
        MutableClock clock = new MutableClock(Instant.parse("2026-01-01T00:00:00Z"));
        AtomicInteger version = new AtomicInteger();
        List<Runnable> queued = new ArrayList<>();
        Executor manualExecutor = queued::add;

        try (RefreshAheadCache<String, String> cache = new RefreshAheadCache<>(
                16, Duration.ofSeconds(10), Duration.ofSeconds(3),
                k -> "v" + version.incrementAndGet(), manualExecutor, clock)) {

            assertEquals(Optional.of("v1"), cache.get("k1"));
            clock.advance(Duration.ofSeconds(7)); // exactly at refreshAt (10 - 3 = 7)

            // Serves old value immediately without waiting for async task
            assertEquals(Optional.of("v1"), cache.get("k1"));
            assertEquals(1, queued.size());
            assertTrue(cache.isRefreshing("k1"));

            // Run queued refresh task
            queued.removeFirst().run();
            assertFalse(cache.isRefreshing("k1"));
            assertEquals(Optional.of("v2"), cache.get("k1"));

            RefreshAheadStats stats = cache.stats();
            assertEquals(1L, stats.refreshTriggers());
            assertEquals(1L, stats.refreshSuccesses());
            assertEquals(0L, stats.refreshFailures());
        }
    }

    @Test
    void testDeduplicatesConcurrentRefreshesForSameKey() throws Exception {
        MutableClock clock = new MutableClock(Instant.parse("2026-01-01T00:00:00Z"));
        AtomicInteger loads = new AtomicInteger();
        CountDownLatch refreshStarted = new CountDownLatch(1);
        CountDownLatch releaseRefresh = new CountDownLatch(1);
        CountDownLatch refreshDone = new CountDownLatch(1);

        ExecutorService pool = Executors.newSingleThreadExecutor();
        try (RefreshAheadCache<String, String> cache = new RefreshAheadCache<>(
                16, Duration.ofSeconds(10), Duration.ofSeconds(4),
                k -> {
                    int n = loads.incrementAndGet();
                    if (n == 2) {
                        refreshStarted.countDown();
                        try {
                            assertTrue(releaseRefresh.await(5, TimeUnit.SECONDS));
                        } catch (InterruptedException e) {
                            Thread.currentThread().interrupt();
                        }
                        refreshDone.countDown();
                    }
                    return "val-" + n;
                }, pool, clock)) {

            assertEquals(Optional.of("val-1"), cache.get("hot"));
            clock.advance(Duration.ofSeconds(7)); // inside refresh window [6, 10)

            // First hit triggers refresh
            assertEquals(Optional.of("val-1"), cache.get("hot"));
            assertTrue(refreshStarted.await(5, TimeUnit.SECONDS));

            // Subsequent hits while refresh is in-flight are deduplicated
            assertEquals(Optional.of("val-1"), cache.get("hot"));
            assertEquals(Optional.of("val-1"), cache.get("hot"));
            assertEquals(Optional.of("val-1"), cache.get("hot"));

            releaseRefresh.countDown();
            assertTrue(refreshDone.await(5, TimeUnit.SECONDS));

            // Wait for cache update completion
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
            while (cache.stats().refreshSuccesses() < 1 && System.nanoTime() < deadline) {
                Thread.yield();
            }

            assertEquals(Optional.of("val-2"), cache.get("hot"));
            assertEquals(1L, cache.stats().refreshTriggers());
            assertEquals(3L, cache.stats().deduplicatedRefreshes());
            assertEquals(2, loads.get());
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void testAsyncRefreshFailurePreservesExistingEntryUntilHardExpiry() {
        MutableClock clock = new MutableClock(Instant.parse("2026-01-01T00:00:00Z"));
        AtomicReference<Boolean> shouldFail = new AtomicReference<>(false);
        List<Runnable> queued = new ArrayList<>();

        try (RefreshAheadCache<String, String> cache = new RefreshAheadCache<>(
                8, Duration.ofSeconds(10), Duration.ofSeconds(3),
                k -> {
                    if (shouldFail.get()) {
                        throw new RuntimeException("origin timeout");
                    }
                    return "ok-v1";
                }, queued::add, clock)) {

            assertEquals(Optional.of("ok-v1"), cache.get("k"));
            shouldFail.set(true);
            clock.advance(Duration.ofSeconds(8)); // in refresh window

            assertEquals(Optional.of("ok-v1"), cache.get("k"));
            queued.removeFirst().run(); // async refresh fails

            assertEquals(1L, cache.stats().refreshFailures());
            // Still serves cached value until t=10
            assertEquals(Optional.of("ok-v1"), cache.get("k"));

            // After hard expiry, sync load throws
            clock.advance(Duration.ofSeconds(3));
            assertThrows(RuntimeException.class, () -> cache.get("k"));
        }
    }

    @Test
    void testHardExpiryReloadAndValidationErrors() {
        MutableClock clock = new MutableClock(Instant.parse("2026-01-01T00:00:00Z"));
        AtomicInteger seq = new AtomicInteger();
        Executor direct = Runnable::run;

        try (RefreshAheadCache<String, String> cache = new RefreshAheadCache<>(
                2, Duration.ofSeconds(10), Duration.ofSeconds(2),
                k -> k + "-" + seq.incrementAndGet(), direct, clock)) {

            assertEquals(Optional.of("a-1"), cache.get("a"));
            assertEquals(Optional.of("b-2"), cache.get("b"));
            assertEquals(Optional.of("c-3"), cache.get("c")); // evicts a
            assertEquals(1L, cache.stats().evictions());

            clock.advance(Duration.ofSeconds(11)); // hard expire b & c
            assertEquals(Optional.of("b-4"), cache.get("b"));
        }

        assertThrows(IllegalArgumentException.class, () ->
                new RefreshAheadCache<String, String>(0, Duration.ofSeconds(10), Duration.ofSeconds(2), k -> k, direct, clock));
        assertThrows(IllegalArgumentException.class, () ->
                new RefreshAheadCache<String, String>(4, Duration.ofSeconds(5), Duration.ofSeconds(5), k -> k, direct, clock));
        assertThrows(IllegalArgumentException.class, () ->
                new RefreshAheadCache<String, String>(4, Duration.ofSeconds(5), Duration.ZERO, k -> k, direct, clock));
    }
}

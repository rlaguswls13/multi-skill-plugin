package com.msp.cache.swr;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class StaleWhileRevalidateCacheTest {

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
    void testFreshWindowServesWithoutOriginCall() {
        MutableClock clock = new MutableClock(Instant.parse("2026-01-01T00:00:00Z"));
        AtomicInteger originCalls = new AtomicInteger();
        List<Runnable> queued = new ArrayList<>();

        try (StaleWhileRevalidateCache<String, String> cache = new StaleWhileRevalidateCache<>(
                16, Duration.ofSeconds(10), Duration.ofSeconds(20), Duration.ofSeconds(60),
                k -> "payload-" + originCalls.incrementAndGet(), queued::add, clock)) {

            SwrLookupResult<String> r1 = cache.getWithState("home");
            assertEquals("payload-1", r1.value());
            assertEquals(SwrState.LOADED, r1.state());
            assertFalse(r1.isStale());

            clock.advance(Duration.ofSeconds(9));
            SwrLookupResult<String> r2 = cache.getWithState("home");
            assertEquals("payload-1", r2.value());
            assertEquals(SwrState.FRESH, r2.state());
            assertFalse(r2.isStale());
            assertEquals(1, originCalls.get());
            assertTrue(queued.isEmpty());
        }
    }

    @Test
    void testStaleWhileRevalidateServesStaleImmediatelyAndDeduplicatesAsyncRefresh() {
        MutableClock clock = new MutableClock(Instant.parse("2026-01-01T00:00:00Z"));
        AtomicInteger version = new AtomicInteger();
        List<Runnable> queued = new ArrayList<>();

        try (StaleWhileRevalidateCache<String, String> cache = new StaleWhileRevalidateCache<>(
                16, Duration.ofSeconds(10), Duration.ofSeconds(20), Duration.ofSeconds(60),
                k -> "v" + version.incrementAndGet(), queued::add, clock)) {

            assertEquals("v1", cache.get("feed"));
            clock.advance(Duration.ofSeconds(15)); // past fresh(10), within swr(30)

            SwrLookupResult<String> stale1 = cache.getWithState("feed");
            SwrLookupResult<String> stale2 = cache.getWithState("feed");
            assertEquals("v1", stale1.value());
            assertEquals(SwrState.STALE_REVALIDATING, stale1.state());
            assertTrue(stale1.isStale());
            assertEquals(SwrState.STALE_REVALIDATING, stale2.state());

            // Only one async revalidation queued
            assertEquals(1, queued.size());
            assertTrue(cache.isRevalidating("feed"));
            assertEquals(1L, cache.stats().deduplicatedRevalidations());

            // Execute background revalidation
            queued.removeFirst().run();
            assertFalse(cache.isRevalidating("feed"));

            SwrLookupResult<String> refreshed = cache.getWithState("feed");
            assertEquals("v2", refreshed.value());
            assertEquals(SwrState.FRESH, refreshed.state());
            assertEquals(1L, cache.stats().asyncRevalidations());
        }
    }

    @Test
    void testStaleIfErrorServesFallbackDuringOriginOutage() {
        MutableClock clock = new MutableClock(Instant.parse("2026-01-01T00:00:00Z"));
        AtomicBoolean originDown = new AtomicBoolean(false);
        List<Runnable> queued = new ArrayList<>();

        try (StaleWhileRevalidateCache<String, String> cache = new StaleWhileRevalidateCache<>(
                16, Duration.ofSeconds(10), Duration.ofSeconds(10), Duration.ofSeconds(60),
                k -> {
                    if (originDown.get()) {
                        throw new IllegalStateException("503 Service Unavailable");
                    }
                    return "healthy-data";
                }, queued::add, clock)) {

            assertEquals("healthy-data", cache.get("catalog"));
            originDown.set(true);

            // Advance past SWR (10+10=20s) but still within SIE (10+60=70s)
            clock.advance(Duration.ofSeconds(35));
            SwrLookupResult<String> fallback = cache.getWithState("catalog");
            assertEquals("healthy-data", fallback.value());
            assertEquals(SwrState.STALE_ON_ERROR, fallback.state());
            assertTrue(fallback.isStale());
            assertEquals(1L, cache.stats().staleOnErrorHits());

            // Advance past SIE (70s total) -> exception must propagate
            clock.advance(Duration.ofSeconds(40));
            assertThrows(IllegalStateException.class, () -> cache.getWithState("catalog"));
        }
    }

    @Test
    void testAsyncRevalidationFailurePreservesStaleEntry() {
        MutableClock clock = new MutableClock(Instant.parse("2026-01-01T00:00:00Z"));
        AtomicBoolean fail = new AtomicBoolean(false);
        List<Runnable> queued = new ArrayList<>();

        try (StaleWhileRevalidateCache<String, String> cache = new StaleWhileRevalidateCache<>(
                16, Duration.ofSeconds(10), Duration.ofSeconds(20), Duration.ofSeconds(60),
                k -> {
                    if (fail.get()) {
                        throw new RuntimeException("transient failure");
                    }
                    return "stable-v1";
                }, queued::add, clock)) {

            assertEquals("stable-v1", cache.get("k"));
            fail.set(true);
            clock.advance(Duration.ofSeconds(12)); // inside SWR

            SwrLookupResult<String> res = cache.getWithState("k");
            assertEquals("stable-v1", res.value());
            assertEquals(SwrState.STALE_REVALIDATING, res.state());
            queued.removeFirst().run(); // async failure

            assertEquals(1L, cache.stats().revalidationFailures());
            assertEquals("stable-v1", cache.get("k"));
        }
    }

    @Test
    void testLruEvictionAndValidationErrors() {
        MutableClock clock = new MutableClock(Instant.parse("2026-01-01T00:00:00Z"));
        try (StaleWhileRevalidateCache<String, String> cache = new StaleWhileRevalidateCache<>(
                2, Duration.ofSeconds(10), Duration.ofSeconds(5), Duration.ofSeconds(10),
                k -> "val-" + k, Runnable::run, clock)) {

            cache.get("a");
            cache.get("b");
            cache.get("a"); // refresh LRU
            cache.get("c"); // evicts b

            assertEquals(2, cache.size());
            assertEquals(1L, cache.stats().evictions());
        }

        assertThrows(IllegalArgumentException.class, () -> new StaleWhileRevalidateCache<String, String>(
                0, Duration.ofSeconds(1), Duration.ZERO, Duration.ZERO, k -> k, Runnable::run, clock));
        assertThrows(IllegalArgumentException.class, () -> new StaleWhileRevalidateCache<String, String>(
                4, Duration.ZERO, Duration.ZERO, Duration.ZERO, k -> k, Runnable::run, clock));
        assertThrows(IllegalArgumentException.class, () -> new StaleWhileRevalidateCache<String, String>(
                4, Duration.ofSeconds(5), Duration.ofSeconds(-1), Duration.ZERO, k -> k, Runnable::run, clock));
    }
}

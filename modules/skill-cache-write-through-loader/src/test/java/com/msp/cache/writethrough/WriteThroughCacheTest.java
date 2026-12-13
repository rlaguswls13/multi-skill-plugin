package com.msp.cache.writethrough;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class WriteThroughCacheTest {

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
    void testSynchronousWriteThroughAndReadHit() {
        Map<String, String> db = new ConcurrentHashMap<>();
        AtomicInteger loadCount = new AtomicInteger();
        WriteThroughStore<String, String> store = WriteThroughStore.of(
                k -> {
                    loadCount.incrementAndGet();
                    return Optional.ofNullable(db.get(k));
                },
                db::put,
                db::remove
        );
        MutableClock clock = new MutableClock(Instant.parse("2026-01-01T00:00:00Z"));
        WriteThroughCache<String, String> cache = new WriteThroughCache<>(10, Duration.ofSeconds(30), store, clock);

        cache.put("user:1", "Alice");
        assertEquals("Alice", db.get("user:1")); // synchronously persisted
        assertEquals(Optional.of("Alice"), cache.get("user:1"));
        assertEquals(0, loadCount.get()); // served from cache, no backing load

        cache.remove("user:1");
        assertFalse(db.containsKey("user:1")); // synchronously deleted
        assertEquals(Optional.empty(), cache.getIfPresent("user:1"));

        WriteThroughStats stats = cache.stats();
        assertEquals(1L, stats.hits());
        assertEquals(1L, stats.writes());
        assertEquals(1L, stats.deletes());
    }

    @Test
    void testReadThroughAutoLoadAndTtlExpiration() {
        Map<String, String> db = new ConcurrentHashMap<>();
        db.put("cfg", "v1");
        AtomicInteger loadCount = new AtomicInteger();
        WriteThroughStore<String, String> store = WriteThroughStore.of(
                k -> {
                    loadCount.incrementAndGet();
                    return Optional.ofNullable(db.get(k));
                },
                db::put,
                db::remove
        );
        MutableClock clock = new MutableClock(Instant.parse("2026-01-01T00:00:00Z"));
        WriteThroughCache<String, String> cache = new WriteThroughCache<>(10, Duration.ofSeconds(10), store, clock);

        // First get -> miss -> load from backing store
        assertEquals(Optional.of("v1"), cache.get("cfg"));
        assertEquals(1, loadCount.get());

        // Second get before TTL -> cache hit
        clock.advance(Duration.ofSeconds(9));
        db.put("cfg", "v2");
        assertEquals(Optional.of("v1"), cache.get("cfg"));
        assertEquals(1, loadCount.get());

        // Advance past TTL -> expires and reloads v2
        clock.advance(Duration.ofSeconds(2));
        assertEquals(Optional.of("v2"), cache.get("cfg"));
        assertEquals(2, loadCount.get());

        WriteThroughStats stats = cache.stats();
        assertEquals(1L, stats.hits());
        assertEquals(2L, stats.misses());
        assertEquals(2L, stats.loads());
        assertEquals(1L, stats.expirations());
    }

    @Test
    void testLruEvictionRespectsMaxSize() {
        Map<String, Integer> db = new ConcurrentHashMap<>();
        WriteThroughStore<String, Integer> store = WriteThroughStore.of(
                k -> Optional.ofNullable(db.get(k)),
                db::put,
                db::remove
        );
        MutableClock clock = new MutableClock(Instant.parse("2026-01-01T00:00:00Z"));
        WriteThroughCache<String, Integer> cache = new WriteThroughCache<>(2, Duration.ofMinutes(5), store, clock);

        cache.put("a", 1);
        cache.put("b", 2);
        // Touch "a" so "b" becomes LRU
        assertEquals(Optional.of(1), cache.get("a"));
        cache.put("c", 3); // evicts "b"

        assertEquals(2, cache.size());
        assertEquals(Optional.of(1), cache.getIfPresent("a"));
        assertEquals(Optional.empty(), cache.getIfPresent("b"));
        assertEquals(Optional.of(3), cache.getIfPresent("c"));
        assertEquals(1L, cache.stats().evictions());
        // Backing store still retains "b"
        assertEquals(2, db.get("b"));
    }

    @Test
    void testPerKeyCoalescingOnConcurrentCacheMiss() throws Exception {
        AtomicInteger loadCount = new AtomicInteger();
        CountDownLatch loadStarted = new CountDownLatch(1);
        CountDownLatch allowLoadFinish = new CountDownLatch(1);

        WriteThroughStore<String, String> store = WriteThroughStore.of(
                k -> {
                    loadCount.incrementAndGet();
                    loadStarted.countDown();
                    try {
                        assertTrue(allowLoadFinish.await(5, TimeUnit.SECONDS));
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    }
                    return Optional.of("loaded-" + k);
                },
                (k, v) -> {},
                k -> {}
        );
        MutableClock clock = new MutableClock(Instant.parse("2026-01-01T00:00:00Z"));
        WriteThroughCache<String, String> cache = new WriteThroughCache<>(10, Duration.ofMinutes(1), store, clock);

        ExecutorService pool = Executors.newFixedThreadPool(4);
        try {
            Future<Optional<String>> f1 = pool.submit(() -> cache.get("hot-key"));
            assertTrue(loadStarted.await(5, TimeUnit.SECONDS));
            Future<Optional<String>> f2 = pool.submit(() -> cache.get("hot-key"));
            Future<Optional<String>> f3 = pool.submit(() -> cache.get("hot-key"));

            // Give followers a brief moment to join inFlightLoads deterministically via polling stats
            long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
            while (cache.stats().coalescedLoads() < 2 && System.nanoTime() < deadline) {
                Thread.yield();
            }
            allowLoadFinish.countDown();

            assertEquals(Optional.of("loaded-hot-key"), f1.get(5, TimeUnit.SECONDS));
            assertEquals(Optional.of("loaded-hot-key"), f2.get(5, TimeUnit.SECONDS));
            assertEquals(Optional.of("loaded-hot-key"), f3.get(5, TimeUnit.SECONDS));
            assertEquals(1, loadCount.get());
            assertEquals(1L, cache.stats().loads());
            assertEquals(2L, cache.stats().coalescedLoads());
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void testWriteFailureDoesNotPolluteCacheAndValidationChecks() {
        AtomicBoolean failWrites = new AtomicBoolean(true);
        Map<String, String> db = new ConcurrentHashMap<>();
        WriteThroughStore<String, String> store = WriteThroughStore.of(
                k -> Optional.ofNullable(db.get(k)),
                (k, v) -> {
                    if (failWrites.get()) {
                        throw new IllegalStateException("DB down");
                    }
                    db.put(k, v);
                },
                db::remove
        );
        MutableClock clock = new MutableClock(Instant.parse("2026-01-01T00:00:00Z"));
        WriteThroughCache<String, String> cache = new WriteThroughCache<>(5, Duration.ofSeconds(10), store, clock);

        assertThrows(IllegalStateException.class, () -> cache.put("k1", "v1"));
        assertEquals(Optional.empty(), cache.getIfPresent("k1"));
        assertEquals(0L, cache.stats().writes());

        assertThrows(IllegalArgumentException.class, () -> new WriteThroughCache<>(0, Duration.ofSeconds(1), store, clock));
        assertThrows(IllegalArgumentException.class, () -> new WriteThroughCache<>(5, Duration.ZERO, store, clock));
        assertThrows(NullPointerException.class, () -> cache.get(null));
        assertThrows(NullPointerException.class, () -> cache.put("k", null));
    }
}

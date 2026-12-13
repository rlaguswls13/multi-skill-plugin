package com.msp.cache.negative;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class NegativeSentinelCacheTest {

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
    void testCachesAbsentKeyWithSentinelAndPreventsRepeatedOriginMisses() {
        MutableClock clock = new MutableClock(Instant.parse("2026-01-01T00:00:00Z"));
        AtomicInteger dbQueries = new AtomicInteger();
        NegativeSentinelCache<String, String> cache = new NegativeSentinelCache<>(
                16, Duration.ofMinutes(5), Duration.ofSeconds(10), clock);

        // First lookup hits DB -> absent -> caches negative sentinel
        assertEquals(Optional.empty(), cache.get("ghost-id", k -> {
            dbQueries.incrementAndGet();
            return Optional.empty();
        }));
        assertEquals(1, dbQueries.get());
        assertTrue(cache.isNegativelyCached("ghost-id"));

        // Repeated lookups within negativeTtl hit sentinel without touching DB
        for (int i = 0; i < 10; i++) {
            assertEquals(Optional.empty(), cache.get("ghost-id", k -> {
                dbQueries.incrementAndGet();
                return Optional.empty();
            }));
        }
        assertEquals(1, dbQueries.get());

        NegativeCacheStats stats = cache.stats();
        assertEquals(0L, stats.positiveHits());
        assertEquals(10L, stats.negativeHits());
        assertEquals(1L, stats.misses());
        assertEquals(1L, stats.originNegativeLoads());
    }

    @Test
    void testShorterNegativeTtlExpiresBeforePositiveTtl() {
        MutableClock clock = new MutableClock(Instant.parse("2026-01-01T00:00:00Z"));
        Map<String, String> db = new HashMap<>();
        db.put("real", "Alice");
        AtomicInteger dbCalls = new AtomicInteger();

        NegativeSentinelCache<String, String> cache = new NegativeSentinelCache<>(
                16, Duration.ofSeconds(60), Duration.ofSeconds(5), clock);

        assertEquals(Optional.of("Alice"), cache.getNullable("real", k -> {
            dbCalls.incrementAndGet();
            return db.get(k);
        }));
        assertEquals(Optional.empty(), cache.getNullable("missing", k -> {
            dbCalls.incrementAndGet();
            return db.get(k);
        }));
        assertEquals(2, dbCalls.get());

        // Advance 6s -> negative sentinel expires, positive entry still valid!
        clock.advance(Duration.ofSeconds(6));
        db.put("missing", "NewlyCreated");

        assertEquals(Optional.of("Alice"), cache.getNullable("real", k -> {
            dbCalls.incrementAndGet();
            return db.get(k);
        }));
        assertEquals(2, dbCalls.get()); // positive hit!

        assertEquals(Optional.of("NewlyCreated"), cache.getNullable("missing", k -> {
            dbCalls.incrementAndGet();
            return db.get(k);
        }));
        assertEquals(3, dbCalls.get()); // negative expired -> reloaded new value!
        assertFalse(cache.isNegativelyCached("missing"));
        assertEquals(1L, cache.stats().positiveHits());
        assertEquals(1L, cache.stats().expirations());
    }

    @Test
    void testExplicitInvalidateAndPutClearNegativeSentinel() {
        MutableClock clock = new MutableClock(Instant.parse("2026-01-01T00:00:00Z"));
        NegativeSentinelCache<String, String> cache = new NegativeSentinelCache<>(
                16, Duration.ofMinutes(5), Duration.ofSeconds(30), clock);

        cache.putNegative("k1");
        cache.putNegative("k2");
        assertTrue(cache.isNegativelyCached("k1"));
        assertTrue(cache.isNegativelyCached("k2"));

        // Explicit invalidate allows immediate origin reload
        cache.invalidate("k1");
        assertFalse(cache.isNegativelyCached("k1"));
        assertEquals(Optional.of("loaded-k1"), cache.get("k1", k -> Optional.of("loaded-" + k)));

        // Explicit put overwrites negative sentinel with positive entry
        cache.put("k2", "direct-k2");
        assertFalse(cache.isNegativelyCached("k2"));
        assertEquals(Optional.of("direct-k2"), cache.get("k2", k -> Optional.empty()));
        assertEquals(1L, cache.stats().positiveHits());
    }

    @Test
    void testLruEvictionCountsNegativeAndPositiveEntries() {
        MutableClock clock = new MutableClock(Instant.parse("2026-01-01T00:00:00Z"));
        NegativeSentinelCache<String, String> cache = new NegativeSentinelCache<>(
                2, Duration.ofMinutes(5), Duration.ofSeconds(30), clock);

        cache.put("a", "1");
        cache.putNegative("missing-1");
        cache.get("a", k -> Optional.empty()); // touch "a" -> "missing-1" is LRU
        cache.put("b", "2"); // evicts "missing-1"

        assertEquals(2, cache.size());
        assertFalse(cache.isNegativelyCached("missing-1"));
        assertEquals(1L, cache.stats().evictions());
    }

    @Test
    void testValidationErrorsAndHitRateCalculation() {
        MutableClock clock = new MutableClock(Instant.parse("2026-01-01T00:00:00Z"));
        NegativeSentinelCache<String, String> cache = new NegativeSentinelCache<>(
                8, Duration.ofSeconds(30), Duration.ofSeconds(5), clock);

        assertEquals(0.0, cache.stats().hitRate());
        cache.get("x", k -> Optional.empty()); // miss
        cache.get("x", k -> Optional.empty()); // negative hit
        assertEquals(0.5, cache.stats().hitRate(), 1e-9);

        assertThrows(IllegalArgumentException.class, () ->
                new NegativeSentinelCache<>(0, Duration.ofSeconds(10), Duration.ofSeconds(5), clock));
        assertThrows(IllegalArgumentException.class, () ->
                new NegativeSentinelCache<>(4, Duration.ZERO, Duration.ofSeconds(5), clock));
        assertThrows(IllegalArgumentException.class, () ->
                new NegativeSentinelCache<>(4, Duration.ofSeconds(10), Duration.ofSeconds(-1), clock));
        assertThrows(NullPointerException.class, () -> cache.get(null, k -> Optional.empty()));
    }
}

package com.msp.cache.xfetch;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class XFetchCacheTest {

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
    void testTracksComputeDeltaAndServesHitWhenRandomIsHigh() {
        MutableClock clock = new MutableClock(Instant.parse("2026-01-01T00:00:00Z"));
        AtomicInteger loads = new AtomicInteger();
        // rand = 0.99 => -ln(0.99) ~= 0.01005 => earlyGap ~= 10ms for delta=1s
        XFetchCache<String, String> cache = new XFetchCache<>(16, Duration.ofSeconds(10), 1.0, clock, () -> 0.99);

        String v1 = cache.get("report", k -> {
            clock.advance(Duration.ofSeconds(1)); // simulated 1s compute delta
            return "v" + loads.incrementAndGet();
        });
        assertEquals("v1", v1);
        assertEquals(Optional.of(Duration.ofSeconds(1)), cache.getLastDelta("report"));

        // 5s remaining (> 10ms earlyGap) -> cache hit, no early refresh
        clock.advance(Duration.ofSeconds(5));
        assertEquals("v1", cache.get("report", k -> "v" + loads.incrementAndGet()));
        assertEquals(1, loads.get());
        assertEquals(1L, cache.stats().hits());
        assertEquals(0L, cache.stats().earlyRecomputations());
    }

    @Test
    void testDeterministicProbabilisticEarlyExpirationTriggersBeforeHardExpiry() {
        MutableClock clock = new MutableClock(Instant.parse("2026-01-01T00:00:00Z"));
        AtomicInteger loads = new AtomicInteger();
        AtomicReference<Double> nextRand = new AtomicReference<>(0.5);

        // ttl=10s, beta=1.0
        XFetchCache<String, String> cache = new XFetchCache<>(16, Duration.ofSeconds(10), 1.0, clock, nextRand::get);

        // Initial load takes delta = 2s -> expiresAt = t + 12s
        String v1 = cache.get("hot", k -> {
            clock.advance(Duration.ofSeconds(2));
            return "v" + loads.incrementAndGet();
        });
        assertEquals("v1", v1);

        // Advance 8s -> remaining = 2s.
        // With rand = e^-1 (~0.367879), -delta * beta * ln(rand) = 2s * 1.0 * 1.0 = 2s >= 2s -> triggers early refresh!
        clock.advance(Duration.ofSeconds(8));
        nextRand.set(Math.exp(-1.0));

        String v2 = cache.get("hot", k -> {
            clock.advance(Duration.ofSeconds(2));
            return "v" + loads.incrementAndGet();
        });
        assertEquals("v2", v2);
        assertEquals(2, loads.get());
        assertEquals(1L, cache.stats().earlyRecomputations());
        assertEquals(0L, cache.stats().expiredRecomputations());
    }

    @Test
    void testHigherBetaTriggersEarlierRecomputation() {
        Instant now = Instant.parse("2026-01-01T00:00:08Z");
        Instant expiry = Instant.parse("2026-01-01T00:00:10Z"); // remaining = 2s
        Duration delta = Duration.ofSeconds(1);
        double rand = Math.exp(-1.0); // -ln(rand) = 1.0

        // beta=1.0 -> earlyGap = 1s < 2s -> false
        assertFalse(XFetchCache.shouldTriggerEarlyExpiration(now, delta, 1.0, expiry, rand));
        // beta=2.0 -> earlyGap = 2s >= 2s -> true
        assertTrue(XFetchCache.shouldTriggerEarlyExpiration(now, delta, 2.0, expiry, rand));
    }

    @Test
    void testHardExpirationAndLruEviction() {
        MutableClock clock = new MutableClock(Instant.parse("2026-01-01T00:00:00Z"));
        AtomicInteger loads = new AtomicInteger();
        // rand = 1.0 -> -ln(1.0) = 0 -> never early refreshes
        XFetchCache<String, String> cache = new XFetchCache<>(2, Duration.ofSeconds(5), 1.0, clock, () -> 1.0);

        cache.put("a", "va", Duration.ofMillis(100));
        cache.put("b", "vb", Duration.ofMillis(100));
        assertEquals("va", cache.get("a", k -> "reloaded")); // touch a -> b is LRU
        cache.put("c", "vc", Duration.ofMillis(100)); // evicts b

        assertEquals(2, cache.size());
        assertEquals(1L, cache.stats().evictions());

        // Advance past hard TTL
        clock.advance(Duration.ofSeconds(6));
        assertEquals("fresh-1", cache.get("a", k -> "fresh-" + loads.incrementAndGet()));
        assertEquals(1L, cache.stats().expiredRecomputations());
    }

    @Test
    void testValidationErrorsAndZeroRandClamp() {
        MutableClock clock = new MutableClock(Instant.parse("2026-01-01T00:00:00Z"));
        // rand = 0.0 should safely clamp to Double.MIN_NORMAL without NaN/Infinity issues
        Instant now = Instant.parse("2026-01-01T00:00:00Z");
        Instant expiry = now.plusSeconds(10);
        assertTrue(XFetchCache.shouldTriggerEarlyExpiration(now, Duration.ofSeconds(1), 1.0, expiry, 0.0));

        assertThrows(IllegalArgumentException.class, () -> new XFetchCache<>(0, Duration.ofSeconds(5), 1.0, clock, () -> 0.5));
        assertThrows(IllegalArgumentException.class, () -> new XFetchCache<>(4, Duration.ZERO, 1.0, clock, () -> 0.5));
        assertThrows(IllegalArgumentException.class, () -> new XFetchCache<>(4, Duration.ofSeconds(5), 0.0, clock, () -> 0.5));
        assertThrows(IllegalArgumentException.class, () -> new XFetchCache<>(4, Duration.ofSeconds(5), Double.NaN, clock, () -> 0.5));
    }
}

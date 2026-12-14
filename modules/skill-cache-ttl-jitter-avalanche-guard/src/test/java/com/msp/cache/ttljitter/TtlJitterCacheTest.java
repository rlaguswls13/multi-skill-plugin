package com.msp.cache.ttljitter;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class TtlJitterCacheTest {

    private static final class MutableClock extends Clock {
        private Instant now;
        MutableClock(Instant start) { this.now = start; }
        void advance(Duration d) { this.now = this.now.plus(d); }
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return now; }
    }

    @Test
    void spreadsExpirationTimesAcrossJitterBounds() {
        var clock = new MutableClock(Instant.parse("2026-06-01T00:00:00Z"));
        double[] samples = {0.0, 0.5, 1.0};
        AtomicInteger idx = new AtomicInteger();
        var cache = new TtlJitterCache<String, String>(Duration.ofSeconds(100), 0.2, clock, () -> samples[idx.getAndIncrement()]);

        Instant eMin = cache.put("k1", "v1"); // 80s
        Instant eMid = cache.put("k2", "v2"); // 100s
        Instant eMax = cache.put("k3", "v3"); // 120s

        assertEquals(Instant.parse("2026-06-01T00:01:20Z"), eMin);
        assertEquals(Instant.parse("2026-06-01T00:01:40Z"), eMid);
        assertEquals(Instant.parse("2026-06-01T00:02:00Z"), eMax);
    }

    @Test
    void expiresEntriesGraduallyInsteadOfSimultaneously() {
        var clock = new MutableClock(Instant.parse("2026-06-01T00:00:00Z"));
        double[] samples = {0.0, 1.0};
        AtomicInteger idx = new AtomicInteger();
        var cache = new TtlJitterCache<String, String>(Duration.ofSeconds(100), 0.2, clock, () -> samples[idx.getAndIncrement()]);
        cache.put("early", "1"); // 80s
        cache.put("late", "2");  // 120s

        clock.advance(Duration.ofSeconds(90));
        assertTrue(cache.get("early").isEmpty());
        assertEquals(Optional.of("2"), cache.get("late"));
        assertEquals(1, cache.size());
    }

    @Test
    void rejectsInvalidJitterConfiguration() {
        assertThrows(IllegalArgumentException.class, () -> new TtlJitterCache<>(Duration.ZERO, 0.1));
        assertThrows(IllegalArgumentException.class, () -> new TtlJitterCache<>(Duration.ofSeconds(10), 1.0));
        assertThrows(IllegalArgumentException.class, () -> new TtlJitterCache<>(Duration.ofSeconds(10), -0.1));
    }
}

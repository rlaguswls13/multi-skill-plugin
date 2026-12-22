package com.msp.obs.leakcanary;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class WeakRefLeakCanaryLiteTest {

    private static final class MutableClock extends Clock {
        private final AtomicReference<Instant> now;
        MutableClock(Instant start) { this.now = new AtomicReference<>(start); }
        void advance(Duration d) { now.updateAndGet(i -> i.plus(d)); }
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return now.get(); }
    }

    @Test
    void reportsStronglyRetainedObjectPastGracePeriod() {
        MutableClock clock = new MutableClock(Instant.parse("2026-01-01T00:00:00Z"));
        var canary = new WeakRefLeakCanaryLite(clock, Duration.ofSeconds(10));
        Object strongPin = new Object();
        canary.watch(strongPin, "session-handler");

        assertTrue(canary.retainedSuspects().isEmpty());
        clock.advance(Duration.ofSeconds(15));

        var suspects = canary.retainedSuspects();
        assertEquals(1, suspects.size());
        assertEquals("session-handler", suspects.get(0).label());
        assertNotNull(strongPin);
    }

    @Test
    void tracksMultipleWatchedEntries() {
        var canary = new WeakRefLeakCanaryLite(Clock.systemUTC(), Duration.ZERO);
        Object a = new Object();
        Object b = new Object();
        canary.watch(a, "a");
        canary.watch(b, "b");
        assertEquals(2, canary.watchedCount());
        assertEquals(2, canary.retainedSuspects().size());
    }

    @Test
    void rejectsNegativeGracePeriod() {
        assertThrows(IllegalArgumentException.class,
                () -> new WeakRefLeakCanaryLite(Clock.systemUTC(), Duration.ofSeconds(-1)));
    }
}

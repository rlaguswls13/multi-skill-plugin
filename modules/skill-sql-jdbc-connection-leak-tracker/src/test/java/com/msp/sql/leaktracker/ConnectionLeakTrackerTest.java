package com.msp.sql.leaktracker;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class ConnectionLeakTrackerTest {

    private static Clock mutableClock(AtomicReference<Instant> ref) {
        return new Clock() {
            @Override public java.time.ZoneId getZone() { return ZoneOffset.UTC; }
            @Override public Clock withZone(java.time.ZoneId zone) { return this; }
            @Override public Instant instant() { return ref.get(); }
        };
    }

    @Test
    void detectsLeakedConnectionsExceedingThreshold() {
        var now = new AtomicReference<>(Instant.parse("2026-12-15T00:00:00Z"));
        var tracker = new ConnectionLeakTracker(mutableClock(now), Duration.ofSeconds(30));

        tracker.onBorrow("conn-1");
        tracker.onBorrow("conn-2");
        now.set(now.get().plusSeconds(10));
        assertTrue(tracker.onReturn("conn-2"));
        assertTrue(tracker.detectLeaks().isEmpty());

        now.set(now.get().plusSeconds(25));
        var leaks = tracker.detectLeaks();
        assertEquals(1, leaks.size());
        assertEquals("conn-1", leaks.get(0).connectionId());
        assertTrue(leaks.get(0).stackTrace().length > 0);
    }

    @Test
    void tracksActiveCountAccurately() {
        var tracker = new ConnectionLeakTracker(Clock.systemUTC(), Duration.ofSeconds(5));
        tracker.onBorrow("c1");
        assertEquals(1, tracker.activeCount());
        assertTrue(tracker.onReturn("c1"));
        assertFalse(tracker.onReturn("c1"));
        assertEquals(0, tracker.activeCount());
    }

    @Test
    void rejectsNonPositiveThreshold() {
        assertThrows(IllegalArgumentException.class, () -> new ConnectionLeakTracker(Clock.systemUTC(), Duration.ZERO));
    }
}

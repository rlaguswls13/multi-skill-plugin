package com.msp.val.dupsubmit;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class DuplicateSubmissionGuardTest {

    private static Clock mutableClock(AtomicReference<Instant> ref) {
        return new Clock() {
            @Override public ZoneId getZone() { return ZoneOffset.UTC; }
            @Override public Clock withZone(ZoneId zone) { return this; }
            @Override public Instant instant() { return ref.get(); }
        };
    }

    @Test
    void blocksDuplicateWithinWindowAndAllowsAfterExpiry() {
        AtomicReference<Instant> now = new AtomicReference<>(Instant.parse("2026-01-01T00:00:00Z"));
        DuplicateSubmissionGuard guard = new DuplicateSubmissionGuard(mutableClock(now), Duration.ofSeconds(10));

        assertTrue(guard.tryAcquire("u1", "pay", "order=1&amt=500"));
        assertFalse(guard.tryAcquire("u1", "pay", "order=1&amt=500"));

        now.set(now.get().plusSeconds(11));
        assertTrue(guard.tryAcquire("u1", "pay", "order=1&amt=500"));
    }

    @Test
    void allowsDifferentPayloadOrActorSimultaneously() {
        DuplicateSubmissionGuard guard = new DuplicateSubmissionGuard(Clock.systemUTC(), Duration.ofMinutes(1));
        assertTrue(guard.tryAcquire("u1", "pay", "p1"));
        assertTrue(guard.tryAcquire("u1", "pay", "p2"));
        assertTrue(guard.tryAcquire("u2", "pay", "p1"));
    }

    @Test
    void purgesExpiredEntries() {
        AtomicReference<Instant> now = new AtomicReference<>(Instant.parse("2026-01-01T00:00:00Z"));
        DuplicateSubmissionGuard guard = new DuplicateSubmissionGuard(mutableClock(now), Duration.ofSeconds(5));
        guard.tryAcquire("u1", "submit", "body");
        now.set(now.get().plusSeconds(6));
        assertEquals(1, guard.purgeExpired());
    }
}

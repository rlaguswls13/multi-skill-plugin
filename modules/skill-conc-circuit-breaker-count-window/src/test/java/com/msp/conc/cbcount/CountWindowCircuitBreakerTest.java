package com.msp.conc.cbcount;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class CountWindowCircuitBreakerTest {

    private static Clock mutableClock(AtomicReference<Instant> ref) {
        return new Clock() {
            @Override public ZoneOffset getZone() { return ZoneOffset.UTC; }
            @Override public Clock withZone(java.time.ZoneId zone) { return this; }
            @Override public Instant instant() { return ref.get(); }
        };
    }

    @Test
    void opensWhenFailureRateReachesThresholdAfterMinimumCalls() {
        AtomicReference<Instant> now = new AtomicReference<>(Instant.parse("2026-01-01T00:00:00Z"));
        var cb = new CountWindowCircuitBreaker(4, 4, 0.5, Duration.ofSeconds(10), 2, mutableClock(now));

        cb.recordSuccess();
        cb.recordSuccess();
        cb.recordFailure();
        assertEquals(CountWindowCircuitBreaker.State.CLOSED, cb.state());
        cb.recordFailure(); // 2/4 = 0.5 -> OPEN
        assertEquals(CountWindowCircuitBreaker.State.OPEN, cb.state());
        assertThrows(CountWindowCircuitBreaker.CircuitOpenException.class, () -> cb.execute(() -> "x"));
    }

    @Test
    void transitionsToHalfOpenThenClosedAfterSuccessfulProbes() {
        AtomicReference<Instant> now = new AtomicReference<>(Instant.parse("2026-01-01T00:00:00Z"));
        var cb = new CountWindowCircuitBreaker(2, 2, 0.5, Duration.ofSeconds(10), 2, mutableClock(now));

        cb.recordFailure();
        cb.recordFailure();
        assertEquals(CountWindowCircuitBreaker.State.OPEN, cb.state());

        now.set(now.get().plusSeconds(11));
        assertEquals(CountWindowCircuitBreaker.State.HALF_OPEN, cb.state());
        assertEquals("ok1", cb.execute(() -> "ok1"));
        assertEquals(CountWindowCircuitBreaker.State.HALF_OPEN, cb.state());
        assertEquals("ok2", cb.execute(() -> "ok2"));
        assertEquals(CountWindowCircuitBreaker.State.CLOSED, cb.state());
    }

    @Test
    void reopensImmediatelyIfHalfOpenProbeFails() {
        AtomicReference<Instant> now = new AtomicReference<>(Instant.parse("2026-01-01T00:00:00Z"));
        var cb = new CountWindowCircuitBreaker(2, 2, 0.5, Duration.ofSeconds(5), 2, mutableClock(now));

        cb.recordFailure();
        cb.recordFailure();
        now.set(now.get().plusSeconds(6));
        assertEquals(CountWindowCircuitBreaker.State.HALF_OPEN, cb.state());

        assertThrows(RuntimeException.class, () -> cb.execute(() -> { throw new RuntimeException("still broken"); }));
        assertEquals(CountWindowCircuitBreaker.State.OPEN, cb.state());
    }

    @Test
    void evictsOldFailuresAsRingBufferSlides() {
        AtomicReference<Instant> now = new AtomicReference<>(Instant.parse("2026-01-01T00:00:00Z"));
        var cb = new CountWindowCircuitBreaker(4, 4, 0.75, Duration.ofSeconds(5), 1, mutableClock(now));

        cb.recordFailure();
        cb.recordFailure();
        cb.recordSuccess();
        cb.recordSuccess();
        assertEquals(0.5, cb.failureRate(), 1e-9);
        cb.recordSuccess(); // evicts first failure
        assertEquals(0.25, cb.failureRate(), 1e-9);
    }

    @Test
    void validatesConfigurationBounds() {
        assertThrows(IllegalArgumentException.class, () ->
                new CountWindowCircuitBreaker(0, 1, 0.5, Duration.ofSeconds(1), 1, Clock.systemUTC()));
        assertThrows(IllegalArgumentException.class, () ->
                new CountWindowCircuitBreaker(4, 5, 0.5, Duration.ofSeconds(1), 1, Clock.systemUTC()));
    }
}

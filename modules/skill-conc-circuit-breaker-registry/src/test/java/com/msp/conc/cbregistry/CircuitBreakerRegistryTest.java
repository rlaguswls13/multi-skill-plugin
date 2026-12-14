package com.msp.conc.cbregistry;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class CircuitBreakerRegistryTest {

    private static Clock mutableClock(AtomicReference<Instant> ref) {
        return new Clock() {
            @Override public java.time.ZoneId getZone() { return ZoneOffset.UTC; }
            @Override public Clock withZone(java.time.ZoneId zone) { return this; }
            @Override public Instant instant() { return ref.get(); }
        };
    }

    @Test
    void tripsOpenTransitionsHalfOpenAndRecoversToClosed() {
        var now = new AtomicReference<>(Instant.parse("2026-12-15T00:00:00Z"));
        var reg = new CircuitBreakerRegistry(new CircuitBreakerRegistry.Config(2, 2, Duration.ofSeconds(10)), mutableClock(now));
        var cb = reg.getOrCreate("payments");

        cb.recordFailure();
        assertEquals(CircuitBreakerRegistry.State.CLOSED, cb.state());
        cb.recordFailure();
        assertEquals(CircuitBreakerRegistry.State.OPEN, cb.state());
        assertThrows(CircuitBreakerRegistry.CircuitOpenException.class, () -> cb.execute(() -> "x"));

        now.set(now.get().plusSeconds(10));
        assertEquals(CircuitBreakerRegistry.State.HALF_OPEN, cb.state());
        assertEquals("ok", cb.execute(() -> "ok"));
        assertEquals("ok", cb.execute(() -> "ok"));
        assertEquals(CircuitBreakerRegistry.State.CLOSED, cb.state());
    }

    @Test
    void isolatesNamedBreakersAndProvidesSnapshot() {
        var reg = new CircuitBreakerRegistry(new CircuitBreakerRegistry.Config(1, 1, Duration.ofSeconds(5)), Clock.systemUTC());
        reg.getOrCreate("svc-a").recordFailure();
        reg.getOrCreate("svc-b").recordSuccess();
        var snap = reg.snapshotStates();
        assertEquals(CircuitBreakerRegistry.State.OPEN, snap.get("svc-a"));
        assertEquals(CircuitBreakerRegistry.State.CLOSED, snap.get("svc-b"));
    }

    @Test
    void supportsManualReset() {
        var reg = new CircuitBreakerRegistry(new CircuitBreakerRegistry.Config(1, 1, Duration.ofMinutes(1)), Clock.systemUTC());
        var cb = reg.getOrCreate("svc");
        cb.recordFailure();
        assertEquals(CircuitBreakerRegistry.State.OPEN, cb.state());
        cb.reset();
        assertEquals(CircuitBreakerRegistry.State.CLOSED, cb.state());
    }
}

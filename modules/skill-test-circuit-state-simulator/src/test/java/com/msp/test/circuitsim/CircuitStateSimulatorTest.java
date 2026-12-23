package com.msp.test.circuitsim;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class CircuitStateSimulatorTest {

    private static Clock mutableClock(AtomicReference<Instant> ref) {
        return new Clock() {
            @Override public ZoneId getZone() { return ZoneOffset.UTC; }
            @Override public Clock withZone(ZoneId zone) { return this; }
            @Override public Instant instant() { return ref.get(); }
        };
    }

    @Test
    void simulatesFullClosedOpenHalfOpenClosedCycle() {
        AtomicReference<Instant> now = new AtomicReference<>(Instant.parse("2026-01-01T00:00:00Z"));
        var sim = new CircuitStateSimulator(mutableClock(now), 2, Duration.ofSeconds(30), 2);

        assertTrue(sim.allowCall());
        sim.recordFailure();
        sim.recordFailure();
        assertEquals(CircuitStateSimulator.State.OPEN, sim.state());
        assertFalse(sim.allowCall());

        now.set(now.get().plusSeconds(30));
        assertTrue(sim.allowCall());
        assertEquals(CircuitStateSimulator.State.HALF_OPEN, sim.state());

        sim.recordSuccess();
        sim.recordSuccess();
        assertEquals(CircuitStateSimulator.State.CLOSED, sim.state());
        assertEquals(3, sim.history().size());
    }

    @Test
    void reopensImmediatelyOnHalfOpenFailure() {
        AtomicReference<Instant> now = new AtomicReference<>(Instant.parse("2026-01-01T00:00:00Z"));
        var sim = new CircuitStateSimulator(mutableClock(now), 1, Duration.ofSeconds(10), 2);
        sim.recordFailure();
        now.set(now.get().plusSeconds(10));
        assertTrue(sim.allowCall());
        sim.recordFailure();
        assertEquals(CircuitStateSimulator.State.OPEN, sim.state());
    }

    @Test
    void resetsConsecutiveFailuresOnSuccess() {
        var sim = new CircuitStateSimulator(Clock.systemUTC(), 2, Duration.ofSeconds(10), 1);
        sim.recordFailure();
        sim.recordSuccess();
        sim.recordFailure();
        assertEquals(CircuitStateSimulator.State.CLOSED, sim.state());
    }
}

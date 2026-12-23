package com.msp.obs.deadman;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class HeartbeatDeadmanSwitchTest {

    private static Clock mutableClock(AtomicReference<Instant> ref) {
        return new Clock() {
            @Override public ZoneId getZone() { return ZoneOffset.UTC; }
            @Override public Clock withZone(ZoneId zone) { return this; }
            @Override public Instant instant() { return ref.get(); }
        };
    }

    @Test
    void detectsOverdueJobWhenHeartbeatMissed() {
        AtomicReference<Instant> now = new AtomicReference<>(Instant.parse("2026-01-01T00:00:00Z"));
        HeartbeatDeadmanSwitch sw = new HeartbeatDeadmanSwitch(mutableClock(now));
        sw.register("nightly-etl", Duration.ofMinutes(10));
        sw.register("hourly-sync", Duration.ofMinutes(60));

        now.set(now.get().plus(Duration.ofMinutes(15)));
        assertEquals(List.of("nightly-etl"), sw.overdueJobs());
    }

    @Test
    void resetsTimerOnBeat() {
        AtomicReference<Instant> now = new AtomicReference<>(Instant.parse("2026-01-01T00:00:00Z"));
        HeartbeatDeadmanSwitch sw = new HeartbeatDeadmanSwitch(mutableClock(now));
        sw.register("billing", Duration.ofMinutes(5));

        now.set(now.get().plus(Duration.ofMinutes(4)));
        sw.beat("billing");
        now.set(now.get().plus(Duration.ofMinutes(4)));
        assertTrue(sw.overdueJobs().isEmpty());
    }

    @Test
    void rejectsUnknownJobBeat() {
        HeartbeatDeadmanSwitch sw = new HeartbeatDeadmanSwitch(Clock.systemUTC());
        assertThrows(IllegalArgumentException.class, () -> sw.beat("missing"));
    }
}

package com.msp.sys.procsup;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class ProcessSupervisorRestartPolicyTest {

    private static Clock mutableClock(AtomicReference<Instant> ref) {
        return new Clock() {
            @Override public ZoneOffset getZone() { return ZoneOffset.UTC; }
            @Override public Clock withZone(java.time.ZoneId z) { return this; }
            @Override public Instant instant() { return ref.get(); }
        };
    }

    @Test
    void escalatesBackoffAndGivesUpWhenCrashLimitExceeded() {
        AtomicReference<Instant> now = new AtomicReference<>(Instant.parse("2026-01-01T00:00:00Z"));
        var policy = new ProcessSupervisorRestartPolicy(
                2, Duration.ofSeconds(60), Duration.ofSeconds(1), Duration.ofSeconds(10), mutableClock(now));

        var d1 = policy.onProcessCrash(1);
        assertEquals(ProcessSupervisorRestartPolicy.Action.RESTART, d1.action());
        assertEquals(Duration.ofSeconds(1), d1.backoffDelay());

        var d2 = policy.onProcessCrash(137);
        assertEquals(ProcessSupervisorRestartPolicy.Action.RESTART, d2.action());
        assertEquals(Duration.ofSeconds(2), d2.backoffDelay());

        var d3 = policy.onProcessCrash(137);
        assertEquals(ProcessSupervisorRestartPolicy.Action.GIVE_UP, d3.action());
    }

    @Test
    void forgetsOldCrashesOutsideSlidingWindow() {
        AtomicReference<Instant> now = new AtomicReference<>(Instant.parse("2026-01-01T00:00:00Z"));
        var policy = new ProcessSupervisorRestartPolicy(
                1, Duration.ofSeconds(30), Duration.ofSeconds(1), Duration.ofSeconds(10), mutableClock(now));

        assertEquals(ProcessSupervisorRestartPolicy.Action.RESTART, policy.onProcessCrash(1).action());
        now.set(now.get().plusSeconds(35));
        assertEquals(ProcessSupervisorRestartPolicy.Action.RESTART, policy.onProcessCrash(1).action());
    }

    @Test
    void resetsOnStableRun() {
        var policy = new ProcessSupervisorRestartPolicy(
                1, Duration.ofSeconds(60), Duration.ofSeconds(1), Duration.ofSeconds(10), Clock.systemUTC());
        policy.onProcessCrash(1);
        policy.onStableRun();
        assertEquals(ProcessSupervisorRestartPolicy.Action.RESTART, policy.onProcessCrash(1).action());
    }
}

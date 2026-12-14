package com.msp.time.trialgrace;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

class TrialGracePeriodTrackerTest {

    @Test
    void tracksActiveTrialGraceAndExpiredPhases() {
        var tracker = new TrialGracePeriodTracker(Duration.ofDays(14), Duration.ofDays(3));
        Instant start = Instant.parse("2026-01-01T00:00:00Z");

        var active = tracker.evaluate(start, start.plus(Duration.ofDays(5)));
        assertEquals(TrialGracePeriodTracker.Phase.ACTIVE_TRIAL, active.phase());
        assertEquals(Duration.ofDays(9), active.remainingInCurrentPhase());
        assertTrue(active.accessAllowed());

        var grace = tracker.evaluate(start, start.plus(Duration.ofDays(15)));
        assertEquals(TrialGracePeriodTracker.Phase.GRACE_PERIOD, grace.phase());
        assertEquals(Duration.ofDays(2), grace.remainingInCurrentPhase());
        assertTrue(grace.accessAllowed());

        var expired = tracker.evaluate(start, start.plus(Duration.ofDays(17)));
        assertEquals(TrialGracePeriodTracker.Phase.EXPIRED, expired.phase());
        assertEquals(Duration.ZERO, expired.remainingInCurrentPhase());
        assertFalse(expired.accessAllowed());
    }

    @Test
    void handlesZeroGracePeriodDirectlyToExpired() {
        var tracker = new TrialGracePeriodTracker(Duration.ofDays(7), Duration.ZERO);
        Instant start = Instant.parse("2026-01-01T00:00:00Z");
        var st = tracker.evaluate(start, start.plus(Duration.ofDays(7)));
        assertEquals(TrialGracePeriodTracker.Phase.EXPIRED, st.phase());
    }

    @Test
    void reportsNotStartedBeforeStartInstant() {
        var tracker = new TrialGracePeriodTracker(Duration.ofDays(7), Duration.ofDays(1));
        Instant start = Instant.parse("2026-02-01T00:00:00Z");
        var st = tracker.evaluate(start, Instant.parse("2026-01-31T00:00:00Z"));
        assertEquals(TrialGracePeriodTracker.Phase.NOT_STARTED, st.phase());
        assertFalse(st.accessAllowed());
    }

    @Test
    void exactTrialEndInstantEntersGracePeriod() {
        var tracker = new TrialGracePeriodTracker(Duration.ofDays(10), Duration.ofDays(2));
        Instant start = Instant.parse("2026-01-01T00:00:00Z");
        var st = tracker.evaluate(start, start.plus(Duration.ofDays(10)));
        assertEquals(TrialGracePeriodTracker.Phase.GRACE_PERIOD, st.phase());
    }

    @Test
    void rejectsNonPositiveTrialOrNegativeGrace() {
        assertThrows(IllegalArgumentException.class, () -> new TrialGracePeriodTracker(Duration.ZERO, Duration.ofDays(1)));
        assertThrows(IllegalArgumentException.class, () -> new TrialGracePeriodTracker(Duration.ofDays(1), Duration.ofSeconds(-1)));
    }
}

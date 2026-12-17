package com.msp.time.milestone;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.*;

class CountdownMilestoneTrackerTest {

    @Test
    void evaluatesUpcomingDueSoonAndOverdueMilestones() {
        Clock clock = Clock.fixed(Instant.parse("2026-01-01T12:00:00Z"), ZoneOffset.UTC);
        var tracker = new CountdownMilestoneTracker(clock, Duration.ofHours(2));

        tracker.register("m1", Instant.parse("2026-01-01T00:00:00Z"), Instant.parse("2026-01-02T00:00:00Z"));
        tracker.register("m2", Instant.parse("2026-01-01T00:00:00Z"), Instant.parse("2026-01-01T13:00:00Z"));
        tracker.register("m3", Instant.parse("2026-01-01T00:00:00Z"), Instant.parse("2026-01-01T11:00:00Z"));

        var r1 = tracker.evaluate("m1");
        assertEquals(CountdownMilestoneTracker.Status.UPCOMING, r1.status());
        assertEquals(0.5, r1.progressRatio(), 1e-9);

        assertEquals(CountdownMilestoneTracker.Status.DUE_SOON, tracker.evaluate("m2").status());
        assertEquals(CountdownMilestoneTracker.Status.OVERDUE, tracker.evaluate("m3").status());
    }

    @Test
    void marksMilestoneCompleted() {
        Clock clock = Clock.fixed(Instant.parse("2026-01-01T12:00:00Z"), ZoneOffset.UTC);
        var tracker = new CountdownMilestoneTracker(clock, Duration.ofHours(1));
        tracker.register("m1", Instant.parse("2026-01-01T00:00:00Z"), Instant.parse("2026-01-01T10:00:00Z"));
        tracker.markCompleted("m1");
        assertEquals(CountdownMilestoneTracker.Status.COMPLETED, tracker.evaluate("m1").status());
    }

    @Test
    void rejectsInvertedDates() {
        var tracker = new CountdownMilestoneTracker(Clock.systemUTC(), Duration.ofMinutes(10));
        Instant t = Instant.parse("2026-01-01T00:00:00Z");
        assertThrows(IllegalArgumentException.class, () -> tracker.register("bad", t, t));
    }
}

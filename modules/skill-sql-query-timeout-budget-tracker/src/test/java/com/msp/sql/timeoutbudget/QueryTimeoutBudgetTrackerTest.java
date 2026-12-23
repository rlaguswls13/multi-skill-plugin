package com.msp.sql.timeoutbudget;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class QueryTimeoutBudgetTrackerTest {

    @Test
    void computesCappedJdbcTimeoutSecondsFromRemainingBudget() {
        Instant now = Instant.parse("2026-12-01T00:00:00Z");
        var tracker = new QueryTimeoutBudgetTracker(
                now.plusSeconds(10), Duration.ofSeconds(2), 5, Clock.fixed(now, ZoneOffset.UTC));
        assertEquals(5, tracker.nextJdbcTimeoutSeconds());
    }

    @Test
    void roundsSubSecondBudgetUpToOneSecond() {
        Instant now = Instant.parse("2026-12-01T00:00:00Z");
        var tracker = new QueryTimeoutBudgetTracker(
                now.plusMillis(1400), Duration.ofMillis(200), 10, Clock.fixed(now, ZoneOffset.UTC));
        assertEquals(2, tracker.nextJdbcTimeoutSeconds());
    }

    @Test
    void throwsWhenDeadlineBudgetIsExhausted() {
        Instant now = Instant.parse("2026-12-01T00:00:00Z");
        var tracker = new QueryTimeoutBudgetTracker(
                now.plusMillis(500), Duration.ofSeconds(1), 10, Clock.fixed(now, ZoneOffset.UTC));
        assertThrows(QueryTimeoutBudgetTracker.DeadlineExceededException.class, tracker::nextJdbcTimeoutSeconds);
    }
}

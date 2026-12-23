package com.msp.time.sessionwin;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SessionWindowMergerTest {

    @Test
    void mergesEventsIntoSessionsSeparatedByGap() {
        Instant t0 = Instant.parse("2026-12-01T00:00:00Z");
        // Unsorted input across 2 sessions
        var events = List.of(
                t0.plus(Duration.ofMinutes(50)),
                t0,
                t0.plus(Duration.ofMinutes(10)),
                t0.plus(Duration.ofMinutes(55)),
                t0.plus(Duration.ofMinutes(18))
        );
        var sessions = SessionWindowMerger.merge(events, Duration.ofMinutes(15));
        assertEquals(2, sessions.size());
        assertEquals(3, sessions.get(0).eventCount());
        assertEquals(Duration.ofMinutes(18), sessions.get(0).duration());
        assertEquals(2, sessions.get(1).eventCount());
    }

    @Test
    void returnsEmptyForEmptyInput() {
        assertTrue(SessionWindowMerger.merge(List.of(), Duration.ofMinutes(5)).isEmpty());
    }

    @Test
    void rejectsNegativeGap() {
        assertThrows(IllegalArgumentException.class,
                () -> SessionWindowMerger.merge(List.of(), Duration.ofSeconds(-1)));
    }
}

package com.msp.obs.redtracker;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class RedEndpointTrackerTest {

    @Test
    void tracksRateErrorsAndDurationPerEndpoint() {
        var tracker = new RedEndpointTracker();
        tracker.record("GET /orders", 10.0, 200);
        tracker.record("GET /orders", 30.0, 500);
        tracker.record("GET /orders", 20.0, 200);

        var st = tracker.stats("GET /orders");
        assertEquals(3L, st.requestCount());
        assertEquals(1L, st.errorCount());
        assertEquals(1.0 / 3.0, st.errorRate(), 1e-9);
        assertEquals(20.0, st.averageDurationMs(), 1e-9);
        assertEquals(10.0, st.minDurationMs(), 1e-9);
        assertEquals(30.0, st.maxDurationMs(), 1e-9);
    }

    @Test
    void treats4xxAsNonServerErrorByHttpStatus() {
        var tracker = new RedEndpointTracker();
        tracker.record("POST /login", 5.0, 401);
        assertEquals(0L, tracker.stats("POST /login").errorCount());
    }

    @Test
    void returnsSortedDeterministicSnapshotAcrossEndpoints() {
        var tracker = new RedEndpointTracker();
        tracker.record("POST /z", 12.0, false);
        tracker.record("GET /a", 8.0, false);
        assertEquals(List.of("GET /a", "POST /z"), List.copyOf(tracker.snapshotAll().keySet()));
    }

    @Test
    void returnsZeroStatsForUnknownEndpoint() {
        var st = new RedEndpointTracker().stats("GET /missing");
        assertEquals(0L, st.requestCount());
        assertEquals(0.0, st.averageDurationMs(), 1e-9);
    }

    @Test
    void rejectsNegativeDuration() {
        var tracker = new RedEndpointTracker();
        assertThrows(IllegalArgumentException.class, () -> tracker.record("GET /x", -1.0, false));
    }
}

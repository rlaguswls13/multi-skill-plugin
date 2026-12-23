package com.msp.time.watermark;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StreamWatermarkTrackerTest {

    @Test
    void advancesWatermarkMonotonicallyAndDetectsLateEvents() {
        var tracker = new StreamWatermarkTracker(Duration.ofSeconds(10));
        Instant t0 = Instant.parse("2026-12-01T00:01:00Z");

        var o1 = tracker.observe(t0);
        assertFalse(o1.late());
        assertEquals(t0.minusSeconds(10), o1.currentWatermark());

        // Within allowed lateness
        assertFalse(tracker.observe(t0.minusSeconds(5)).late());
        // Beyond watermark -> late!
        assertTrue(tracker.observe(t0.minusSeconds(15)).late());
        assertEquals(1L, tracker.lateEventCount());
    }

    @Test
    void watermarkNeverMovesBackward() {
        var tracker = new StreamWatermarkTracker(Duration.ofSeconds(5));
        Instant t1 = Instant.parse("2026-12-01T00:01:00Z");
        tracker.observe(t1);
        Instant wm1 = tracker.currentWatermark();
        tracker.observe(t1.minusSeconds(30));
        assertEquals(wm1, tracker.currentWatermark());
    }

    @Test
    void rejectsNegativeOutOfOrderness() {
        assertThrows(IllegalArgumentException.class, () -> new StreamWatermarkTracker(Duration.ofSeconds(-1)));
    }
}

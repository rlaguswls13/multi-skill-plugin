package com.msp.msg.ooowindow;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class OutOfOrderDedupWindowTest {

    @Test
    void reordersOutOfOrderEventsAndDeduplicatesIds() {
        var win = new OutOfOrderDedupWindow<String>(Duration.ofSeconds(5));
        Instant t0 = Instant.parse("2026-01-01T00:00:00Z");
        List<OutOfOrderDedupWindow.TimedEvent<String>> emitted = new ArrayList<>();

        emitted.addAll(win.ingest(new OutOfOrderDedupWindow.TimedEvent<>("e2", t0.plusSeconds(3), "second")));
        emitted.addAll(win.ingest(new OutOfOrderDedupWindow.TimedEvent<>("e1", t0.plusSeconds(1), "first")));
        emitted.addAll(win.ingest(new OutOfOrderDedupWindow.TimedEvent<>("e1", t0.plusSeconds(1), "dup")));
        emitted.addAll(win.ingest(new OutOfOrderDedupWindow.TimedEvent<>("e3", t0.plusSeconds(10), "third")));
        emitted.addAll(win.flushAll());

        assertEquals(List.of("first", "second", "third"), emitted.stream().map(OutOfOrderDedupWindow.TimedEvent::payload).toList());
        assertEquals(1L, win.droppedCount());
    }

    @Test
    void dropsEventsOlderThanWatermark() {
        var win = new OutOfOrderDedupWindow<String>(Duration.ofSeconds(5));
        Instant t0 = Instant.parse("2026-01-01T00:00:10Z");
        win.ingest(new OutOfOrderDedupWindow.TimedEvent<>("e1", t0, "now"));
        win.ingest(new OutOfOrderDedupWindow.TimedEvent<>("late", t0.minusSeconds(10), "too-late"));
        assertEquals(1L, win.droppedCount());
        assertEquals(1, win.flushAll().size());
    }

    @Test
    void rejectsNegativeLateness() {
        assertThrows(IllegalArgumentException.class, () -> new OutOfOrderDedupWindow<>(Duration.ofSeconds(-1)));
    }
}

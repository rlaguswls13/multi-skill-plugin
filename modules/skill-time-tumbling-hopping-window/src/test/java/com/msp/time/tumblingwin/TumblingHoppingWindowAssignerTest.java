package com.msp.time.tumblingwin;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class TumblingHoppingWindowAssignerTest {

    @Test
    void assignsEpochAlignedTumblingWindow() {
        Instant ts = Instant.parse("2026-12-01T00:07:30Z");
        var w = TumblingHoppingWindowAssigner.assignTumbling(ts, Duration.ofMinutes(5));
        assertEquals(Instant.parse("2026-12-01T00:05:00Z"), w.start());
        assertEquals(Instant.parse("2026-12-01T00:10:00Z"), w.end());
    }

    @Test
    void assignsOverlappingHoppingWindows() {
        Instant ts = Instant.parse("2026-12-01T00:12:00Z");
        // 10m window sliding every 5m -> belongs to [00:10..00:20] and [00:05..00:15]
        var windows = TumblingHoppingWindowAssigner.assignHopping(ts, Duration.ofMinutes(10), Duration.ofMinutes(5));
        assertEquals(2, windows.size());
        assertEquals(Instant.parse("2026-12-01T00:10:00Z"), windows.get(0).start());
        assertEquals(Instant.parse("2026-12-01T00:05:00Z"), windows.get(1).start());
    }

    @Test
    void rejectsSlideLargerThanWindowSize() {
        assertThrows(IllegalArgumentException.class, () ->
                TumblingHoppingWindowAssigner.assignHopping(Instant.EPOCH, Duration.ofMinutes(5), Duration.ofMinutes(10)));
    }
}

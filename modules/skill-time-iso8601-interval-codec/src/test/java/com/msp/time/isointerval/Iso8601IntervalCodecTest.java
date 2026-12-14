package com.msp.time.isointerval;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

class Iso8601IntervalCodecTest {

    @Test
    void parsesAllThreeIso8601IntervalForms() {
        var i1 = Iso8601IntervalCodec.parse("2026-12-15T00:00:00Z/2026-12-15T02:00:00Z");
        var i2 = Iso8601IntervalCodec.parse("2026-12-15T00:00:00Z/PT2H");
        var i3 = Iso8601IntervalCodec.parse("PT2H/2026-12-15T02:00:00Z");
        assertEquals(i1, i2);
        assertEquals(i1, i3);
        assertEquals(Duration.ofHours(2), i1.duration());
        assertEquals("2026-12-15T00:00:00Z/PT2H", i1.toIsoStartDuration());
    }

    @Test
    void checksContainmentAndOverlap() {
        var a = Iso8601IntervalCodec.parse("2026-12-15T00:00:00Z/PT1H");
        var b = Iso8601IntervalCodec.parse("2026-12-15T00:30:00Z/PT1H");
        assertTrue(a.overlaps(b));
        assertTrue(a.contains(Instant.parse("2026-12-15T00:30:00Z")));
        assertFalse(a.contains(Instant.parse("2026-12-15T01:00:00Z")));
    }

    @Test
    void rejectsMalformedOrReversedIntervals() {
        assertThrows(IllegalArgumentException.class, () -> Iso8601IntervalCodec.parse("PT1H/PT2H"));
        assertThrows(IllegalArgumentException.class, () -> Iso8601IntervalCodec.parse("2026-12-15T02:00:00Z/2026-12-15T01:00:00Z"));
    }
}

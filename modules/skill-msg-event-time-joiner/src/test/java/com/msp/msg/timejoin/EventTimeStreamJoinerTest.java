package com.msp.msg.timejoin;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

class EventTimeStreamJoinerTest {

    @Test
    void joinsEventsWithinTimeWindowRegardlessOfArrivalOrder() {
        var joiner = new EventTimeStreamJoiner<String, String, String>(Duration.ofSeconds(10));
        Instant t0 = Instant.parse("2026-01-01T00:00:00Z");

        assertTrue(joiner.onLeft("ord-1", t0, "CREATED").isEmpty());
        var matches = joiner.onRight("ord-1", t0.plusSeconds(8), "PAID");
        assertEquals(1, matches.size());
        assertEquals("CREATED", matches.get(0).left().value());
        assertEquals("PAID", matches.get(0).right().value());
    }

    @Test
    void doesNotJoinOutsideWindowAndEvictsByWatermark() {
        var joiner = new EventTimeStreamJoiner<String, String, String>(Duration.ofSeconds(5));
        Instant t0 = Instant.parse("2026-01-01T00:00:00Z");

        joiner.onLeft("ord-1", t0, "CREATED");
        assertTrue(joiner.onRight("ord-1", t0.plusSeconds(20), "PAID").isEmpty());

        joiner.evictBefore(t0.plusSeconds(10));
        assertTrue(joiner.onRight("ord-1", t0.plusSeconds(2), "LATE").isEmpty());
    }

    @Test
    void rejectsNegativeWindow() {
        assertThrows(IllegalArgumentException.class, () -> new EventTimeStreamJoiner<>(Duration.ofSeconds(-1)));
    }
}

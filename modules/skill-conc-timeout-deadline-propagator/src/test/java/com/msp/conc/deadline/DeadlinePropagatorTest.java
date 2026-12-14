package com.msp.conc.deadline;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.*;

class DeadlinePropagatorTest {

    @Test
    void tightensNestedDeadlinesAndRestoresPrevious() {
        Clock clock = Clock.fixed(Instant.parse("2026-12-15T00:00:00Z"), ZoneOffset.UTC);
        Instant outer = Instant.parse("2026-12-15T00:00:10Z");
        Instant looser = Instant.parse("2026-12-15T00:01:00Z");
        Instant tighter = Instant.parse("2026-12-15T00:00:03Z");

        DeadlinePropagator.runWithDeadline(outer, () -> {
            assertEquals(Duration.ofSeconds(10), DeadlinePropagator.remaining(clock));
            DeadlinePropagator.runWithDeadline(looser, () -> {
                assertEquals(outer, DeadlinePropagator.currentDeadline().orElseThrow());
                return null;
            });
            DeadlinePropagator.runWithDeadline(tighter, () -> {
                assertEquals(tighter, DeadlinePropagator.currentDeadline().orElseThrow());
                return null;
            });
            assertEquals(outer, DeadlinePropagator.currentDeadline().orElseThrow());
            return null;
        });
        assertTrue(DeadlinePropagator.currentDeadline().isEmpty());
    }

    @Test
    void throwsWhenDeadlineExpired() {
        Clock clock = Clock.fixed(Instant.parse("2026-12-15T00:00:10Z"), ZoneOffset.UTC);
        assertThrows(DeadlinePropagator.DeadlineExceededException.class, () ->
                DeadlinePropagator.runWithDeadline(Instant.parse("2026-12-15T00:00:05Z"), () -> {
                    DeadlinePropagator.checkNotExpired(clock);
                    return null;
                }));
    }

    @Test
    void serializesHeaderEpochMillis() {
        Instant d = Instant.ofEpochMilli(1_765_000_000_123L);
        assertEquals(d, DeadlinePropagator.fromHeaderValue(DeadlinePropagator.toHeaderValue(d)));
    }
}

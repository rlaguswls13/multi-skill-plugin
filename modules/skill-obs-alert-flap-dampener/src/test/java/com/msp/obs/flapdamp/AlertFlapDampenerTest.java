package com.msp.obs.flapdamp;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

class AlertFlapDampenerTest {

    @Test
    void suppressesFlappingAlertAndRecoversAfterCooldown() {
        var dampener = new AlertFlapDampener(3, Duration.ofMinutes(5), Duration.ofMinutes(2));
        Instant t = Instant.parse("2026-12-15T00:00:00Z");

        assertFalse(dampener.shouldSuppress(true, t));
        assertFalse(dampener.shouldSuppress(false, t.plusSeconds(10)));
        assertFalse(dampener.shouldSuppress(true, t.plusSeconds(20)));
        // 3rd transition triggers flapping suppression
        assertTrue(dampener.shouldSuppress(false, t.plusSeconds(30)));
        assertTrue(dampener.isFlapping(t.plusSeconds(60)));
        assertFalse(dampener.shouldSuppress(false, t.plusSeconds(160)));
    }

    @Test
    void doesNotSuppressStableAlert() {
        var dampener = new AlertFlapDampener(3, Duration.ofMinutes(5), Duration.ofMinutes(1));
        Instant t = Instant.parse("2026-12-15T00:00:00Z");
        for (int i = 0; i < 10; i++) {
            assertFalse(dampener.shouldSuppress(true, t.plusSeconds(i * 10L)));
        }
    }

    @Test
    void rejectsNonPositiveMaxTransitions() {
        assertThrows(IllegalArgumentException.class, () -> new AlertFlapDampener(0, Duration.ofMinutes(1), Duration.ofMinutes(1)));
    }
}

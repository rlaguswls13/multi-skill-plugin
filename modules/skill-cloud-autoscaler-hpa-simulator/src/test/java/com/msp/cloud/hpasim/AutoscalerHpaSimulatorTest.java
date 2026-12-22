package com.msp.cloud.hpasim;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

class AutoscalerHpaSimulatorTest {

    private final AutoscalerHpaSimulator.HpaPolicy policy = new AutoscalerHpaSimulator.HpaPolicy(
            2, 10, 50.0, 0.10, Duration.ofSeconds(30), Duration.ofSeconds(120));

    @Test
    void scalesUpRespectsToleranceAndEnforcesCooldown() {
        var hpa = new AutoscalerHpaSimulator(policy, 2);
        Instant t0 = Instant.parse("2026-01-01T00:00:00Z");

        // 53% is within 10% tolerance of 50%
        assertFalse(hpa.evaluate(53.0, t0).changed());

        // 100% -> ceil(2 * 2.0) = 4
        var up = hpa.evaluate(100.0, t0.plusSeconds(10));
        assertTrue(up.changed());
        assertEquals(4, up.desiredReplicas());

        // 10s later still in 30s scale-up cooldown
        var cool = hpa.evaluate(100.0, t0.plusSeconds(20));
        assertFalse(cool.changed());
        assertEquals("SCALE_UP_COOLDOWN", cool.reason());
    }

    @Test
    void scalesDownClampedAtMinReplicas() {
        var hpa = new AutoscalerHpaSimulator(policy, 6);
        Instant t0 = Instant.parse("2026-01-01T00:00:00Z");
        var down = hpa.evaluate(10.0, t0);
        assertTrue(down.changed());
        assertEquals(2, down.desiredReplicas());
    }

    @Test
    void rejectsInvalidPolicyBounds() {
        assertThrows(IllegalArgumentException.class,
                () -> new AutoscalerHpaSimulator.HpaPolicy(0, 5, 50.0, 0.1, Duration.ZERO, Duration.ZERO));
    }
}

package com.msp.time.rampup;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

class RateScheduleRampUpTest {

    @Test
    void rampsLinearlyFromStartToTarget() {
        Instant t0 = Instant.parse("2026-12-01T00:00:00Z");
        var ramp = new RateScheduleRampUp(100.0, 500.0, Duration.ofMinutes(10), RateScheduleRampUp.Curve.LINEAR, 1);
        assertEquals(100.0, ramp.rateAt(t0, t0), 1e-6);
        assertEquals(300.0, ramp.rateAt(t0, t0.plus(Duration.ofMinutes(5))), 1e-6);
        assertEquals(500.0, ramp.rateAt(t0, t0.plus(Duration.ofMinutes(10))), 1e-6);
        assertTrue(ramp.isComplete(t0, t0.plus(Duration.ofMinutes(10))));
    }

    @Test
    void supportsStepAndExponentialCurves() {
        Instant t0 = Instant.parse("2026-12-01T00:00:00Z");
        var step = new RateScheduleRampUp(0.0, 100.0, Duration.ofSeconds(100), RateScheduleRampUp.Curve.STEP, 4);
        assertEquals(25.0, step.rateAt(t0, t0.plusSeconds(30)), 1e-6);

        var exp = new RateScheduleRampUp(0.0, 100.0, Duration.ofSeconds(100), RateScheduleRampUp.Curve.EXPONENTIAL, 1);
        double mid = exp.rateAt(t0, t0.plusSeconds(50));
        assertTrue(mid > 0.0 && mid < 50.0);
    }

    @Test
    void rejectsInvalidBounds() {
        assertThrows(IllegalArgumentException.class,
                () -> new RateScheduleRampUp(500.0, 100.0, Duration.ofMinutes(5), RateScheduleRampUp.Curve.LINEAR, 1));
    }
}

package com.msp.time.reliability;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class MtbfMttrCalculatorTest {

    @Test
    void computesMttrMtbfAndAvailabilityFromOutages() {
        Instant t0 = Instant.parse("2026-12-01T00:00:00Z");
        var outages = List.of(
                new MtbfMttrCalculator.Outage(t0.plusSeconds(100), t0.plusSeconds(160)), // 60s
                new MtbfMttrCalculator.Outage(t0.plusSeconds(500), t0.plusSeconds(540))  // 40s
        );
        var metrics = MtbfMttrCalculator.calculate(Duration.ofSeconds(1000), outages);
        assertEquals(2, metrics.incidentCount());
        assertEquals(Duration.ofSeconds(100), metrics.totalDowntime());
        assertEquals(Duration.ofSeconds(50), metrics.mttr());
        assertEquals(Duration.ofSeconds(450), metrics.mtbf());
        assertEquals(0.90, metrics.availabilityRatio(), 1e-9);
    }

    @Test
    void handlesZeroOutagesAsFullAvailability() {
        var metrics = MtbfMttrCalculator.calculate(Duration.ofHours(24), List.of());
        assertEquals(1.0, metrics.availabilityRatio(), 1e-12);
        assertEquals(Duration.ZERO, metrics.mttr());
    }

    @Test
    void rejectsInvertedOutageOrZeroWindow() {
        Instant t0 = Instant.parse("2026-12-01T00:00:00Z");
        assertThrows(IllegalArgumentException.class, () -> new MtbfMttrCalculator.Outage(t0, t0.minusSeconds(1)));
        assertThrows(IllegalArgumentException.class, () -> MtbfMttrCalculator.calculate(Duration.ZERO, List.of()));
    }
}

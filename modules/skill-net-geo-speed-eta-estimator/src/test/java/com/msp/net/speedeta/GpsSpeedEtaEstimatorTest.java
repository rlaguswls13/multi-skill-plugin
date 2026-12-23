package com.msp.net.speedeta;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GpsSpeedEtaEstimatorTest {

    @Test
    void computesSpeedAndFiltersGpsJumpOutliers() {
        Instant t0 = Instant.parse("2026-12-01T00:00:00Z");
        List<GpsSpeedEtaEstimator.GpsPoint> track = List.of(
                new GpsSpeedEtaEstimator.GpsPoint(37.5000, 127.0000, t0),
                new GpsSpeedEtaEstimator.GpsPoint(37.5090, 127.0000, t0.plusSeconds(60)), // ~1km in 1m = 60 km/h
                new GpsSpeedEtaEstimator.GpsPoint(38.9000, 127.0000, t0.plusSeconds(65)), // outlier teleport!
                new GpsSpeedEtaEstimator.GpsPoint(37.5180, 127.0000, t0.plusSeconds(120))
        );
        var summary = GpsSpeedEtaEstimator.analyzeTrack(track, 180.0);
        assertEquals(1, summary.filteredOutliers());
        assertTrue(summary.averageSpeedKmh() > 50.0 && summary.averageSpeedKmh() < 70.0);
    }

    @Test
    void estimatesEtaFromRemainingDistanceAndSpeed() {
        assertEquals(Duration.ofMinutes(30), GpsSpeedEtaEstimator.estimateEta(30_000.0, 60.0));
    }

    @Test
    void rejectsNonPositiveSpeed() {
        assertThrows(IllegalArgumentException.class, () -> GpsSpeedEtaEstimator.estimateEta(1000.0, 0.0));
    }
}

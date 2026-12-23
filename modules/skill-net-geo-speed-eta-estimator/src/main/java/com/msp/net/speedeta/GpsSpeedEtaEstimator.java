package com.msp.net.speedeta;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Analyzes GPS track samples to filter teleport/outlier spikes, compute average moving speed,
 * and estimate ETA for a remaining distance.
 */
public final class GpsSpeedEtaEstimator {

    private static final double EARTH_RADIUS_METERS = 6_371_000.0;

    public record GpsPoint(double lat, double lon, Instant timestamp) {}

    public record TrackSummary(
            double totalDistanceMeters,
            double averageSpeedKmh,
            int filteredOutliers,
            Duration elapsed) {}

    private GpsSpeedEtaEstimator() {
    }

    public static TrackSummary analyzeTrack(List<GpsPoint> points, double maxPlausibleSpeedKmh) {
        Objects.requireNonNull(points, "points must not be null");
        if (maxPlausibleSpeedKmh <= 0.0) {
            throw new IllegalArgumentException("maxPlausibleSpeedKmh must be > 0");
        }
        if (points.size() < 2) {
            return new TrackSummary(0.0, 0.0, 0, Duration.ZERO);
        }
        List<GpsPoint> clean = new ArrayList<>();
        clean.add(points.get(0));
        int outliers = 0;
        double totalDist = 0.0;
        long totalSeconds = 0L;

        for (int i = 1; i < points.size(); i++) {
            GpsPoint prev = clean.get(clean.size() - 1);
            GpsPoint curr = points.get(i);
            long dtSec = Duration.between(prev.timestamp(), curr.timestamp()).getSeconds();
            if (dtSec <= 0) {
                outliers++;
                continue;
            }
            double distMeters = haversineMeters(prev.lat(), prev.lon(), curr.lat(), curr.lon());
            double speedKmh = (distMeters / 1000.0) / (dtSec / 3600.0);
            if (speedKmh > maxPlausibleSpeedKmh) {
                outliers++;
                continue;
            }
            clean.add(curr);
            totalDist += distMeters;
            totalSeconds += dtSec;
        }
        double avgKmh = totalSeconds == 0 ? 0.0 : (totalDist / 1000.0) / (totalSeconds / 3600.0);
        return new TrackSummary(totalDist, avgKmh, outliers, Duration.ofSeconds(totalSeconds));
    }

    public static Duration estimateEta(double remainingMeters, double speedKmh) {
        if (remainingMeters < 0.0 || speedKmh <= 0.0) {
            throw new IllegalArgumentException("remainingMeters must be >= 0 and speedKmh > 0");
        }
        double hours = (remainingMeters / 1000.0) / speedKmh;
        return Duration.ofSeconds(Math.round(hours * 3600.0));
    }

    static double haversineMeters(double lat1, double lon1, double lat2, double lon2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        return 2.0 * EARTH_RADIUS_METERS * Math.atan2(Math.sqrt(a), Math.sqrt(1.0 - a));
    }
}

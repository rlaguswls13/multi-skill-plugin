package com.msp.net.corridor;

import java.util.List;
import java.util.Objects;

/**
 * Determines whether a GPS position stays within a configured corridor buffer (in meters)
 * of a planned polyline route and returns the minimum lateral distance to the route.
 */
public final class RouteCorridorMatcher {

    private static final double METERS_PER_DEG_LAT = 111_320.0;

    public record GeoPoint(double lat, double lon) {}

    public record CorridorCheck(boolean insideCorridor, double distanceMeters, int nearestSegmentIndex) {}

    private RouteCorridorMatcher() {
    }

    public static CorridorCheck check(List<GeoPoint> route, GeoPoint position, double corridorRadiusMeters) {
        Objects.requireNonNull(route, "route must not be null");
        Objects.requireNonNull(position, "position must not be null");
        if (route.size() < 2 || corridorRadiusMeters < 0.0) {
            throw new IllegalArgumentException("route needs >= 2 points and radius >= 0");
        }
        double minDist = Double.POSITIVE_INFINITY;
        int bestSeg = 0;
        for (int i = 0; i < route.size() - 1; i++) {
            double d = pointToSegmentMeters(position, route.get(i), route.get(i + 1));
            if (d < minDist) {
                minDist = d;
                bestSeg = i;
            }
        }
        return new CorridorCheck(minDist <= corridorRadiusMeters, minDist, bestSeg);
    }

    private static double pointToSegmentMeters(GeoPoint p, GeoPoint a, GeoPoint b) {
        double cosLat = Math.cos(Math.toRadians(p.lat()));
        double px = p.lon() * METERS_PER_DEG_LAT * cosLat;
        double py = p.lat() * METERS_PER_DEG_LAT;
        double ax = a.lon() * METERS_PER_DEG_LAT * cosLat;
        double ay = a.lat() * METERS_PER_DEG_LAT;
        double bx = b.lon() * METERS_PER_DEG_LAT * cosLat;
        double by = b.lat() * METERS_PER_DEG_LAT;

        double dx = bx - ax;
        double dy = by - ay;
        double lenSq = dx * dx + dy * dy;
        double t = lenSq == 0.0 ? 0.0 : Math.max(0.0, Math.min(1.0, ((px - ax) * dx + (py - ay) * dy) / lenSq));
        double projX = ax + t * dx;
        double projY = ay + t * dy;
        return Math.hypot(px - projX, py - projY);
    }
}

package com.msp.net.geobearing;

/**
 * Spherical trigonometry calculator for initial/final azimuth bearing, great-circle midpoint,
 * and destination coordinates given a start point, bearing (degrees), and distance (meters).
 */
public final class GeoBearingDestinationCalc {

    public static final double EARTH_RADIUS_METERS = 6_371_008.8;

    public record GeoPoint(double latitude, double longitude) {
        public GeoPoint {
            if (latitude < -90.0 || latitude > 90.0 || longitude < -180.0 || longitude > 180.0) {
                throw new IllegalArgumentException("Invalid geo point: (" + latitude + ", " + longitude + ")");
            }
        }
    }

    private GeoBearingDestinationCalc() {}

    public static double initialBearingDegrees(GeoPoint from, GeoPoint to) {
        double lat1 = Math.toRadians(from.latitude());
        double lat2 = Math.toRadians(to.latitude());
        double dLon = Math.toRadians(to.longitude() - from.longitude());
        double y = Math.sin(dLon) * Math.cos(lat2);
        double x = Math.cos(lat1) * Math.sin(lat2) - Math.sin(lat1) * Math.cos(lat2) * Math.cos(dLon);
        return normalizeDegrees(Math.toDegrees(Math.atan2(y, x)));
    }

    public static double finalBearingDegrees(GeoPoint from, GeoPoint to) {
        return normalizeDegrees(initialBearingDegrees(to, from) + 180.0);
    }

    public static GeoPoint destination(GeoPoint start, double bearingDegrees, double distanceMeters) {
        if (distanceMeters < 0) {
            throw new IllegalArgumentException("distanceMeters must be non-negative");
        }
        double lat1 = Math.toRadians(start.latitude());
        double lon1 = Math.toRadians(start.longitude());
        double brng = Math.toRadians(bearingDegrees);
        double angDist = distanceMeters / EARTH_RADIUS_METERS;

        double sinLat2 = Math.sin(lat1) * Math.cos(angDist) + Math.cos(lat1) * Math.sin(angDist) * Math.cos(brng);
        double lat2 = Math.asin(Math.max(-1.0, Math.min(1.0, sinLat2)));
        double lon2 = lon1 + Math.atan2(
                Math.sin(brng) * Math.sin(angDist) * Math.cos(lat1),
                Math.cos(angDist) - Math.sin(lat1) * Math.sin(lat2));

        double normLon = ((Math.toDegrees(lon2) + 540.0) % 360.0) - 180.0;
        return new GeoPoint(Math.toDegrees(lat2), normLon);
    }

    public static GeoPoint midpoint(GeoPoint a, GeoPoint b) {
        double lat1 = Math.toRadians(a.latitude());
        double lon1 = Math.toRadians(a.longitude());
        double lat2 = Math.toRadians(b.latitude());
        double dLon = Math.toRadians(b.longitude() - a.longitude());

        double bx = Math.cos(lat2) * Math.cos(dLon);
        double by = Math.cos(lat2) * Math.sin(dLon);
        double lat3 = Math.atan2(Math.sin(lat1) + Math.sin(lat2),
                Math.hypot(Math.cos(lat1) + bx, by));
        double lon3 = lon1 + Math.atan2(by, Math.cos(lat1) + bx);
        double normLon = ((Math.toDegrees(lon3) + 540.0) % 360.0) - 180.0;
        return new GeoPoint(Math.toDegrees(lat3), normLon);
    }

    private static double normalizeDegrees(double deg) {
        return (deg % 360.0 + 360.0) % 360.0;
    }
}

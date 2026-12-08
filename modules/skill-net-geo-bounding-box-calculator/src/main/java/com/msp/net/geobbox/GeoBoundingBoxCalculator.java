package com.msp.net.geobbox;

/**
 * Pure Java 21 WGS-84 spherical bounding box calculator and Haversine distance utility.
 *
 * <p>Uses the IUGG/WGS-84 mean Earth radius ({@code 6371.0088 km}) and handles both
 * polar clamping and {@code ±180°} antimeridian wrap-around.</p>
 */
public final class GeoBoundingBoxCalculator {

    /**
     * IUGG / WGS-84 mean Earth radius in kilometers.
     */
    public static final double EARTH_RADIUS_KM = 6371.0088;

    private static final double MIN_LAT_RAD = -Math.PI / 2.0;
    private static final double MAX_LAT_RAD = Math.PI / 2.0;
    private static final double MIN_LON_RAD = -Math.PI;
    private static final double MAX_LON_RAD = Math.PI;
    private static final double TWO_PI = 2.0 * Math.PI;

    private GeoBoundingBoxCalculator() {
    }

    /**
     * Computes the spherical bounding box enclosing all points within {@code radiusKm}
     * of {@code (latitude, longitude)}.
     *
     * @param latitude  center latitude in degrees {@code [-90, 90]}
     * @param longitude center longitude in degrees {@code [-180, 180]}
     * @param radiusKm  search radius in kilometers ({@code >= 0})
     * @return calculated {@link GeoBoundingBox}
     */
    public static GeoBoundingBox calculate(double latitude, double longitude, double radiusKm) {
        GeoPoint.validate(latitude, longitude);
        if (!Double.isFinite(radiusKm) || radiusKm < 0.0) {
            throw new IllegalArgumentException("radiusKm must be finite and >= 0: " + radiusKm);
        }
        if (radiusKm == 0.0) {
            return new GeoBoundingBox(latitude, latitude, longitude, longitude);
        }

        double radDist = radiusKm / EARTH_RADIUS_KM;
        if (radDist >= Math.PI) {
            return new GeoBoundingBox(-90.0, 90.0, -180.0, 180.0);
        }

        double latRad = Math.toRadians(latitude);
        double lonRad = Math.toRadians(longitude);

        double minLatRad = latRad - radDist;
        double maxLatRad = latRad + radDist;

        double minLonDeg;
        double maxLonDeg;

        if (minLatRad > MIN_LAT_RAD && maxLatRad < MAX_LAT_RAD) {
            double cosLat = Math.cos(latRad);
            double sinRatio = Math.sin(radDist) / cosLat;
            if (sinRatio >= 1.0) {
                minLonDeg = -180.0;
                maxLonDeg = 180.0;
            } else {
                double deltaLon = Math.asin(sinRatio);
                double minLonRad = lonRad - deltaLon;
                double maxLonRad = lonRad + deltaLon;
                if (minLonRad < MIN_LON_RAD) {
                    minLonRad += TWO_PI;
                }
                if (maxLonRad > MAX_LON_RAD) {
                    maxLonRad -= TWO_PI;
                }
                minLonDeg = clamp(Math.toDegrees(minLonRad), -180.0, 180.0);
                maxLonDeg = clamp(Math.toDegrees(maxLonRad), -180.0, 180.0);
            }
        } else {
            // A pole lies within the search radius -> spans all longitudes
            minLatRad = Math.max(minLatRad, MIN_LAT_RAD);
            maxLatRad = Math.min(maxLatRad, MAX_LAT_RAD);
            minLonDeg = -180.0;
            maxLonDeg = 180.0;
        }

        double minLatDeg = clamp(Math.toDegrees(minLatRad), -90.0, 90.0);
        double maxLatDeg = clamp(Math.toDegrees(maxLatRad), -90.0, 90.0);
        return new GeoBoundingBox(minLatDeg, maxLatDeg, minLonDeg, maxLonDeg);
    }

    /**
     * Computes the spherical bounding box around {@code center} with radius {@code radiusKm}.
     */
    public static GeoBoundingBox calculate(GeoPoint center, double radiusKm) {
        if (center == null) {
            throw new IllegalArgumentException("Center GeoPoint must not be null");
        }
        return calculate(center.latitude(), center.longitude(), radiusKm);
    }

    /**
     * Computes the great-circle Haversine distance in kilometers between two WGS-84 coordinates.
     */
    public static double haversineDistanceKm(double lat1, double lon1, double lat2, double lon2) {
        GeoPoint.validate(lat1, lon1);
        GeoPoint.validate(lat2, lon2);

        double lat1Rad = Math.toRadians(lat1);
        double lat2Rad = Math.toRadians(lat2);
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);

        double sinHalfLat = Math.sin(dLat / 2.0);
        double sinHalfLon = Math.sin(dLon / 2.0);
        double a = sinHalfLat * sinHalfLat
                + Math.cos(lat1Rad) * Math.cos(lat2Rad) * sinHalfLon * sinHalfLon;
        double c = 2.0 * Math.atan2(Math.sqrt(Math.min(1.0, a)), Math.sqrt(Math.max(0.0, 1.0 - a)));
        return EARTH_RADIUS_KM * c;
    }

    /**
     * Computes the great-circle Haversine distance in kilometers between two {@link GeoPoint}s.
     */
    public static double haversineDistanceKm(GeoPoint a, GeoPoint b) {
        if (a == null || b == null) {
            throw new IllegalArgumentException("GeoPoints must not be null");
        }
        return haversineDistanceKm(a.latitude(), a.longitude(), b.latitude(), b.longitude());
    }

    /**
     * Returns {@code true} if {@code candidate} is within {@code radiusKm} great-circle distance
     * of {@code center}, using bounding-box pre-filtering before exact Haversine evaluation.
     */
    public static boolean isWithinRadius(GeoPoint center, GeoPoint candidate, double radiusKm) {
        GeoBoundingBox box = calculate(center, radiusKm);
        if (!box.contains(candidate)) {
            return false;
        }
        return haversineDistanceKm(center, candidate) <= radiusKm;
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }
}

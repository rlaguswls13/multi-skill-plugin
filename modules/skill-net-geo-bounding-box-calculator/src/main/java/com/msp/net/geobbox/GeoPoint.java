package com.msp.net.geobbox;

/**
 * Immutable WGS-84 geographic coordinate point {@code (latitude, longitude)} in decimal degrees.
 */
public record GeoPoint(double latitude, double longitude) {

    public GeoPoint {
        validate(latitude, longitude);
    }

    public static void validate(double latitude, double longitude) {
        if (!Double.isFinite(latitude) || latitude < -90.0 || latitude > 90.0) {
            throw new IllegalArgumentException("Latitude must be finite and in [-90, 90]: " + latitude);
        }
        if (!Double.isFinite(longitude) || longitude < -180.0 || longitude > 180.0) {
            throw new IllegalArgumentException("Longitude must be finite and in [-180, 180]: " + longitude);
        }
    }
}

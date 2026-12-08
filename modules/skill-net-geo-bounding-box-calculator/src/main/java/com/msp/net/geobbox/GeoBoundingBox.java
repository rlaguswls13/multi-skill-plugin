package com.msp.net.geobbox;

import java.util.List;

/**
 * Immutable WGS-84 geographic bounding box with antimeridian ({@code ±180°}) crossing support.
 *
 * <p>When the box crosses the antimeridian (e.g. near Fiji or eastern Russia),
 * {@code minLon > maxLon} holds and {@link #crossesAntimeridian()} returns {@code true}.
 * In that case, a longitude {@code lon} is inside if {@code lon >= minLon || lon <= maxLon}.</p>
 */
public record GeoBoundingBox(
        double minLat,
        double maxLat,
        double minLon,
        double maxLon
) {
    public GeoBoundingBox {
        if (!Double.isFinite(minLat) || !Double.isFinite(maxLat)
                || minLat < -90.0 || maxLat > 90.0 || minLat > maxLat) {
            throw new IllegalArgumentException(
                    "Invalid latitude bounds: [" + minLat + ", " + maxLat + "]");
        }
        if (!Double.isFinite(minLon) || !Double.isFinite(maxLon)
                || minLon < -180.0 || minLon > 180.0 || maxLon < -180.0 || maxLon > 180.0) {
            throw new IllegalArgumentException(
                    "Invalid longitude bounds: [" + minLon + ", " + maxLon + "]");
        }
    }

    /**
     * Returns {@code true} if this bounding box wraps across the {@code ±180°} antimeridian.
     */
    public boolean crossesAntimeridian() {
        return minLon > maxLon;
    }

    /**
     * Checks whether the given coordinate lies inside this bounding box (inclusive),
     * handling antimeridian wrap-around accurately.
     */
    public boolean contains(double latitude, double longitude) {
        GeoPoint.validate(latitude, longitude);
        boolean latIn = latitude >= minLat && latitude <= maxLat;
        boolean lonIn = crossesAntimeridian()
                ? (longitude >= minLon || longitude <= maxLon)
                : (longitude >= minLon && longitude <= maxLon);
        return latIn && lonIn;
    }

    /**
     * Checks whether the given {@link GeoPoint} lies inside this bounding box (inclusive).
     */
    public boolean contains(GeoPoint point) {
        if (point == null) {
            throw new IllegalArgumentException("GeoPoint must not be null");
        }
        return contains(point.latitude(), point.longitude());
    }

    /**
     * Splits an antimeridian-crossing bounding box into two non-crossing boxes
     * ({@code [minLon, 180]} and {@code [-180, maxLon]}) suitable for SQL {@code BETWEEN} queries.
     * If the box does not cross the antimeridian, returns a single-element list containing {@code this}.
     */
    public List<GeoBoundingBox> splitAtAntimeridian() {
        if (!crossesAntimeridian()) {
            return List.of(this);
        }
        return List.of(
                new GeoBoundingBox(minLat, maxLat, minLon, 180.0),
                new GeoBoundingBox(minLat, maxLat, -180.0, maxLon)
        );
    }
}

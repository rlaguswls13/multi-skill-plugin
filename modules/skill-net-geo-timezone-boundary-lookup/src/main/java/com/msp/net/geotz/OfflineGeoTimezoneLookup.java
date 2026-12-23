package com.msp.net.geotz;

import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;

/**
 * Pure Java 21 offline IANA timezone and UTC offset estimator using major region bounding boxes
 * with longitudinal solar-time fallback.
 */
public final class OfflineGeoTimezoneLookup {

    private record RegionBox(double minLat, double maxLat, double minLon, double maxLon, String zoneId) {
        boolean contains(double lat, double lon) {
            return lat >= minLat && lat <= maxLat && lon >= minLon && lon <= maxLon;
        }
    }

    private static final List<RegionBox> REGIONS = List.of(
            new RegionBox(33.0, 38.7, 124.5, 131.0, "Asia/Seoul"),
            new RegionBox(24.0, 45.6, 129.0, 146.0, "Asia/Tokyo"),
            new RegionBox(18.0, 53.6, 73.5, 135.0, "Asia/Shanghai"),
            new RegionBox(1.1, 1.5, 103.5, 104.2, "Asia/Singapore"),
            new RegionBox(49.5, 61.0, -8.5, 2.0, "Europe/London"),
            new RegionBox(41.0, 51.5, -5.0, 9.5, "Europe/Paris"),
            new RegionBox(47.2, 55.1, 5.8, 15.1, "Europe/Berlin"),
            new RegionBox(36.0, 45.0, -79.5, -67.0, "America/New_York"),
            new RegionBox(32.5, 49.0, -124.5, -114.0, "America/Los_Angeles"),
            new RegionBox(-38.0, -28.0, 141.0, 154.0, "Australia/Sydney")
    );

    private OfflineGeoTimezoneLookup() {
    }

    public static ZoneId lookup(double latitude, double longitude) {
        if (latitude < -90.0 || latitude > 90.0 || longitude < -180.0 || longitude > 180.0) {
            throw new IllegalArgumentException("Invalid lat/lon: " + latitude + ", " + longitude);
        }
        for (RegionBox box : REGIONS) {
            if (box.contains(latitude, longitude)) {
                return ZoneId.of(box.zoneId());
            }
        }
        int offsetHours = (int) Math.round(longitude / 15.0);
        offsetHours = Math.max(-12, Math.min(14, offsetHours));
        return ZoneOffset.ofHours(offsetHours);
    }

    public static ZoneOffset estimatedUtcOffset(double latitude, double longitude) {
        ZoneId zone = lookup(latitude, longitude);
        return zone.getRules().getStandardOffset(java.time.Instant.EPOCH);
    }
}

package com.msp.net.geotz;

import org.junit.jupiter.api.Test;

import java.time.ZoneId;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.*;

class OfflineGeoTimezoneLookupTest {

    @Test
    void resolvesKnownMetropolitanRegions() {
        assertEquals(ZoneId.of("Asia/Seoul"), OfflineGeoTimezoneLookup.lookup(37.5665, 126.9780));
        assertEquals(ZoneId.of("America/New_York"), OfflineGeoTimezoneLookup.lookup(40.7128, -74.0060));
        assertEquals(ZoneId.of("Europe/London"), OfflineGeoTimezoneLookup.lookup(51.5074, -0.1278));
    }

    @Test
    void fallsBackToSolarLongitudeOffsetForOpenOcean() {
        assertEquals(ZoneOffset.UTC, OfflineGeoTimezoneLookup.lookup(0.0, 0.0));
        assertEquals(ZoneOffset.ofHours(4), OfflineGeoTimezoneLookup.lookup(0.0, 60.0));
    }

    @Test
    void rejectsInvalidCoordinates() {
        assertThrows(IllegalArgumentException.class, () -> OfflineGeoTimezoneLookup.lookup(95.0, 0.0));
        assertThrows(IllegalArgumentException.class, () -> OfflineGeoTimezoneLookup.lookup(0.0, 200.0));
    }
}

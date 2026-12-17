package com.msp.net.hexgrid;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class GeoHexGridLiteTest {

    @Test
    void encodesAndDecodesHexCellCenter() {
        var cell = GeoHexGridLite.latLonToHex(37.5665, 126.9780, 7);
        assertTrue(cell.id().startsWith("h7:"));
        var center = GeoHexGridLite.hexToCenter(cell);
        assertEquals(37.5665, center.latitude(), 0.15);
        assertEquals(126.9780, center.longitude(), 0.15);
    }

    @Test
    void computesKRingAndExactHexDistance() {
        var center = GeoHexGridLite.latLonToHex(37.5665, 126.9780, 6);
        assertEquals(6, GeoHexGridLite.neighbors(center).size());
        assertEquals(7, GeoHexGridLite.kRing(center, 1).size());
        assertEquals(19, GeoHexGridLite.kRing(center, 2).size());
        for (var n : GeoHexGridLite.neighbors(center)) {
            assertEquals(1, GeoHexGridLite.hexDistance(center, n));
        }
    }

    @Test
    void validatesCoordinatesAndResolution() {
        assertThrows(IllegalArgumentException.class, () -> GeoHexGridLite.latLonToHex(95.0, 0.0, 5));
        assertThrows(IllegalArgumentException.class, () -> GeoHexGridLite.latLonToHex(0.0, 0.0, 16));
    }
}

package com.msp.net.geobbox;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class GeoBoundingBoxCalculatorTest {

    @Test
    void calculatesSeoulBoundingBoxAndContainsCheck() {
        // Seoul City Hall (37.5665, 126.9780), 10 km radius
        GeoPoint seoul = new GeoPoint(37.5665, 126.9780);
        GeoBoundingBox box = GeoBoundingBoxCalculator.calculate(seoul, 10.0);

        assertFalse(box.crossesAntimeridian());
        assertTrue(box.minLat() < seoul.latitude() && box.maxLat() > seoul.latitude());
        assertTrue(box.minLon() < seoul.longitude() && box.maxLon() > seoul.longitude());

        // Gangnam Station (~8.8 km away) is inside both box and 10 km radius
        GeoPoint gangnam = new GeoPoint(37.4979, 127.0276);
        assertTrue(box.contains(gangnam));
        assertTrue(GeoBoundingBoxCalculator.isWithinRadius(seoul, gangnam, 10.0));

        // Busan (~325 km away) is outside
        GeoPoint busan = new GeoPoint(35.1796, 129.0756);
        assertFalse(box.contains(busan));
        assertFalse(GeoBoundingBoxCalculator.isWithinRadius(seoul, busan, 10.0));
    }

    @Test
    void calculatesAccurateHaversineDistance() {
        // Seoul to Busan is ~325 km
        double seoulToBusan = GeoBoundingBoxCalculator.haversineDistanceKm(
                37.5665, 126.9780, 35.1796, 129.0756);
        assertEquals(325.0, seoulToBusan, 2.0);

        // Identical point has zero distance
        assertEquals(0.0, GeoBoundingBoxCalculator.haversineDistanceKm(0.0, 0.0, 0.0, 0.0), 1e-9);
    }

    @Test
    void handlesAntimeridianCrossingAndSqlSplit() {
        // Fiji near 179.5°E with 150 km radius crosses +180° into negative longitudes
        GeoPoint fijiEast = new GeoPoint(-16.5, 179.5);
        GeoBoundingBox box = GeoBoundingBoxCalculator.calculate(fijiEast, 150.0);

        assertTrue(box.crossesAntimeridian());
        assertTrue(box.minLon() > 0.0);
        assertTrue(box.maxLon() < 0.0);

        // Point on the western side (-179.5°) should be inside the antimeridian-crossing box
        assertTrue(box.contains(-16.5, -179.5));
        assertTrue(box.contains(-16.5, 179.8));
        // Point on the opposite side of Earth (0.0°) should be outside
        assertFalse(box.contains(-16.5, 0.0));

        // Splitting for SQL BETWEEN queries yields two non-crossing boxes
        List<GeoBoundingBox> split = box.splitAtAntimeridian();
        assertEquals(2, split.size());
        assertFalse(split.get(0).crossesAntimeridian());
        assertFalse(split.get(1).crossesAntimeridian());
        assertEquals(180.0, split.get(0).maxLon());
        assertEquals(-180.0, split.get(1).minLon());
    }

    @Test
    void handlesPolarInclusionAndZeroRadius() {
        // Near North Pole (89.5°N) with 100 km radius includes the pole -> full longitude span
        GeoBoundingBox polarBox = GeoBoundingBoxCalculator.calculate(89.5, 45.0, 100.0);
        assertEquals(90.0, polarBox.maxLat());
        assertEquals(-180.0, polarBox.minLon());
        assertEquals(180.0, polarBox.maxLon());
        assertFalse(polarBox.crossesAntimeridian());

        // Zero radius collapses to exact point
        GeoBoundingBox zeroBox = GeoBoundingBoxCalculator.calculate(37.5665, 126.9780, 0.0);
        assertEquals(37.5665, zeroBox.minLat());
        assertEquals(37.5665, zeroBox.maxLat());
        assertTrue(zeroBox.contains(37.5665, 126.9780));
    }

    @Test
    void rejectsInvalidCoordinatesAndNegativeRadius() {
        assertThrows(IllegalArgumentException.class, () -> new GeoPoint(91.0, 0.0));
        assertThrows(IllegalArgumentException.class, () -> new GeoPoint(0.0, -181.0));
        assertThrows(IllegalArgumentException.class, () -> new GeoPoint(Double.NaN, 0.0));
        assertThrows(IllegalArgumentException.class,
                () -> GeoBoundingBoxCalculator.calculate(37.5, 127.0, -1.0));
        assertThrows(IllegalArgumentException.class,
                () -> GeoBoundingBoxCalculator.calculate(37.5, 127.0, Double.POSITIVE_INFINITY));
    }
}

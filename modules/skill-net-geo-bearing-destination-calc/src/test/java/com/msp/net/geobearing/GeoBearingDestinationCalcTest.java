package com.msp.net.geobearing;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class GeoBearingDestinationCalcTest {

    @Test
    void computesInitialAndFinalBearingBetweenSeoulAndTokyo() {
        var seoul = new GeoBearingDestinationCalc.GeoPoint(37.5665, 126.9780);
        var tokyo = new GeoBearingDestinationCalc.GeoPoint(35.6762, 139.6503);
        double init = GeoBearingDestinationCalc.initialBearingDegrees(seoul, tokyo);
        double fin = GeoBearingDestinationCalc.finalBearingDegrees(seoul, tokyo);
        assertTrue(init > 95.0 && init < 105.0);
        assertTrue(fin > init);
    }

    @Test
    void movesDueNorthBy111KmIncreasesLatitudeByAboutOneDegree() {
        var start = new GeoBearingDestinationCalc.GeoPoint(0.0, 0.0);
        var dest = GeoBearingDestinationCalc.destination(start, 0.0, 111_195.0);
        assertEquals(1.0, dest.latitude(), 0.01);
        assertEquals(0.0, dest.longitude(), 0.001);
    }

    @Test
    void computesMidpointAndRejectsNegativeDistance() {
        var a = new GeoBearingDestinationCalc.GeoPoint(0.0, 0.0);
        var b = new GeoBearingDestinationCalc.GeoPoint(0.0, 10.0);
        var mid = GeoBearingDestinationCalc.midpoint(a, b);
        assertEquals(0.0, mid.latitude(), 0.001);
        assertEquals(5.0, mid.longitude(), 0.001);
        assertThrows(IllegalArgumentException.class, () -> GeoBearingDestinationCalc.destination(a, 90.0, -5.0));
    }
}

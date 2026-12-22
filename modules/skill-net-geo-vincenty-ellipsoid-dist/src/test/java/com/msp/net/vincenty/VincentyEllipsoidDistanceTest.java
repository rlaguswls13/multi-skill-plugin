package com.msp.net.vincenty;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class VincentyEllipsoidDistanceTest {

    @Test
    void computesSeoulToBusanEllipsoidDistance() {
        var res = VincentyEllipsoidDistance.inverse(37.5665, 126.9780, 35.1796, 129.0756);
        assertTrue(res.converged());
        assertEquals(325_000.0, res.distanceMeters(), 5_000.0);
        assertTrue(res.initialBearingDegrees() > 130.0 && res.initialBearingDegrees() < 155.0);
    }

    @Test
    void identicalPointsReturnZeroDistance() {
        var res = VincentyEllipsoidDistance.inverse(37.5, 127.0, 37.5, 127.0);
        assertEquals(0.0, res.distanceMeters(), 1e-9);
        assertTrue(res.converged());
    }

    @Test
    void rejectsOutOfRangeCoordinates() {
        assertThrows(IllegalArgumentException.class,
                () -> VincentyEllipsoidDistance.distanceMeters(91.0, 0.0, 0.0, 0.0));
    }
}

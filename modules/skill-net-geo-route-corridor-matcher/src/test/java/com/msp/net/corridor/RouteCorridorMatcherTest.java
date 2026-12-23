package com.msp.net.corridor;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RouteCorridorMatcherTest {

    @Test
    void detectsPointInsideRouteCorridor() {
        var route = List.of(
                new RouteCorridorMatcher.GeoPoint(37.5000, 127.0000),
                new RouteCorridorMatcher.GeoPoint(37.5000, 127.0200)
        );
        var res = RouteCorridorMatcher.check(route, new RouteCorridorMatcher.GeoPoint(37.5002, 127.0100), 50.0);
        assertTrue(res.insideCorridor());
        assertEquals(0, res.nearestSegmentIndex());
        assertTrue(res.distanceMeters() < 30.0);
    }

    @Test
    void detectsRouteDeviationOutsideCorridor() {
        var route = List.of(
                new RouteCorridorMatcher.GeoPoint(37.5000, 127.0000),
                new RouteCorridorMatcher.GeoPoint(37.5000, 127.0200)
        );
        var res = RouteCorridorMatcher.check(route, new RouteCorridorMatcher.GeoPoint(37.5100, 127.0100), 100.0);
        assertFalse(res.insideCorridor());
        assertTrue(res.distanceMeters() > 1000.0);
    }

    @Test
    void rejectsSinglePointRoute() {
        assertThrows(IllegalArgumentException.class, () -> RouteCorridorMatcher.check(
                List.of(new RouteCorridorMatcher.GeoPoint(0, 0)), new RouteCorridorMatcher.GeoPoint(0, 0), 10.0));
    }
}

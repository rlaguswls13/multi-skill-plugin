package com.msp.math.polygon2d;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PolygonAreaCentroidTest {

    private static final List<PolygonAreaCentroid.Point2D> RECT = List.of(
            new PolygonAreaCentroid.Point2D(0, 0),
            new PolygonAreaCentroid.Point2D(10, 0),
            new PolygonAreaCentroid.Point2D(10, 4),
            new PolygonAreaCentroid.Point2D(0, 4)
    );

    @Test
    void computesAreaViaShoelace() {
        assertEquals(40.0, PolygonAreaCentroid.area(RECT), 1e-9);
    }

    @Test
    void computesCentroidAccurately() {
        var c = PolygonAreaCentroid.centroid(RECT);
        assertEquals(5.0, c.x(), 1e-9);
        assertEquals(2.0, c.y(), 1e-9);
    }

    @Test
    void checksPointInPolygon() {
        assertTrue(PolygonAreaCentroid.containsPoint(RECT, new PolygonAreaCentroid.Point2D(5, 2)));
        assertFalse(PolygonAreaCentroid.containsPoint(RECT, new PolygonAreaCentroid.Point2D(15, 2)));
    }
}

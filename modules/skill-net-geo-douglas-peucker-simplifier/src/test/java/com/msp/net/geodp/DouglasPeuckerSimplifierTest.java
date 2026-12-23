package com.msp.net.geodp;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DouglasPeuckerSimplifierTest {

    @Test
    void removesCollinearAndNearCollinearPoints() {
        var pts = List.of(
                new DouglasPeuckerSimplifier.Point2D(0, 0),
                new DouglasPeuckerSimplifier.Point2D(1, 0.05),
                new DouglasPeuckerSimplifier.Point2D(2, -0.02),
                new DouglasPeuckerSimplifier.Point2D(3, 0)
        );
        var simplified = DouglasPeuckerSimplifier.simplify(pts, 0.1);
        assertEquals(2, simplified.size());
        assertEquals(pts.get(0), simplified.get(0));
        assertEquals(pts.get(3), simplified.get(1));
    }

    @Test
    void preservesSharpCornerExceedingEpsilon() {
        var pts = List.of(
                new DouglasPeuckerSimplifier.Point2D(0, 0),
                new DouglasPeuckerSimplifier.Point2D(5, 4),
                new DouglasPeuckerSimplifier.Point2D(10, 0)
        );
        var simplified = DouglasPeuckerSimplifier.simplify(pts, 1.0);
        assertEquals(3, simplified.size());
    }

    @Test
    void rejectsNegativeEpsilon() {
        assertThrows(IllegalArgumentException.class,
                () -> DouglasPeuckerSimplifier.simplify(List.of(), -0.1));
    }
}

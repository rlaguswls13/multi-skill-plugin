package com.msp.math.convexhull;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ConvexHullAndrew2DTest {

    @Test
    void excludesInteriorPointsFromSquareHull() {
        List<ConvexHullAndrew2D.Point2D> pts = List.of(
                new ConvexHullAndrew2D.Point2D(0, 0),
                new ConvexHullAndrew2D.Point2D(4, 0),
                new ConvexHullAndrew2D.Point2D(4, 4),
                new ConvexHullAndrew2D.Point2D(0, 4),
                new ConvexHullAndrew2D.Point2D(2, 2),
                new ConvexHullAndrew2D.Point2D(1, 3)
        );
        var hull = ConvexHullAndrew2D.computeHull(pts);
        assertEquals(4, hull.size());
        assertFalse(hull.contains(new ConvexHullAndrew2D.Point2D(2, 2)));
    }

    @Test
    void handlesCollinearBoundaryPoints() {
        var hull = ConvexHullAndrew2D.computeHull(List.of(
                new ConvexHullAndrew2D.Point2D(0, 0),
                new ConvexHullAndrew2D.Point2D(1, 0),
                new ConvexHullAndrew2D.Point2D(2, 0),
                new ConvexHullAndrew2D.Point2D(1, 2)
        ));
        assertEquals(3, hull.size());
    }

    @Test
    void handlesSingleOrEmptyInput() {
        assertTrue(ConvexHullAndrew2D.computeHull(List.of()).isEmpty());
        assertEquals(1, ConvexHullAndrew2D.computeHull(List.of(new ConvexHullAndrew2D.Point2D(1, 1))).size());
    }
}

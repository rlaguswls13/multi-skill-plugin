package com.msp.math.seginter;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class LineSegmentIntersectionTest {

    @Test
    void findsExactIntersectionPointForCrossingSegments() {
        var s1 = new LineSegmentIntersection.Segment2D(
                new LineSegmentIntersection.Point2D(0, 0), new LineSegmentIntersection.Point2D(10, 10));
        var s2 = new LineSegmentIntersection.Segment2D(
                new LineSegmentIntersection.Point2D(0, 10), new LineSegmentIntersection.Point2D(10, 0));
        var pt = LineSegmentIntersection.intersectionPoint(s1, s2).orElseThrow();
        assertEquals(5.0, pt.x(), 1e-9);
        assertEquals(5.0, pt.y(), 1e-9);
    }

    @Test
    void returnsEmptyForDisjointParallelSegments() {
        var s1 = new LineSegmentIntersection.Segment2D(
                new LineSegmentIntersection.Point2D(0, 0), new LineSegmentIntersection.Point2D(5, 0));
        var s2 = new LineSegmentIntersection.Segment2D(
                new LineSegmentIntersection.Point2D(0, 2), new LineSegmentIntersection.Point2D(5, 2));
        assertFalse(LineSegmentIntersection.intersects(s1, s2));
        assertTrue(LineSegmentIntersection.intersectionPoint(s1, s2).isEmpty());
    }

    @Test
    void detectsCollinearOverlappingSegments() {
        var s1 = new LineSegmentIntersection.Segment2D(
                new LineSegmentIntersection.Point2D(0, 0), new LineSegmentIntersection.Point2D(5, 0));
        var s2 = new LineSegmentIntersection.Segment2D(
                new LineSegmentIntersection.Point2D(3, 0), new LineSegmentIntersection.Point2D(8, 0));
        assertTrue(LineSegmentIntersection.intersects(s1, s2));
    }
}

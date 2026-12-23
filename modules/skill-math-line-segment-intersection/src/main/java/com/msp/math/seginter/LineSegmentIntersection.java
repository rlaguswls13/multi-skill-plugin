package com.msp.math.seginter;

import java.util.Optional;

/**
 * Pure Java 21 2D line segment intersection detector and exact intersection point solver.
 */
public final class LineSegmentIntersection {

    public record Point2D(double x, double y) {
    }

    public record Segment2D(Point2D p1, Point2D p2) {
    }

    private static final double EPS = 1e-12;

    private LineSegmentIntersection() {
    }

    public static Optional<Point2D> intersectionPoint(Segment2D a, Segment2D b) {
        double rX = a.p2().x() - a.p1().x();
        double rY = a.p2().y() - a.p1().y();
        double sX = b.p2().x() - b.p1().x();
        double sY = b.p2().y() - b.p1().y();
        double denom = rX * sY - rY * sX;
        double qpX = b.p1().x() - a.p1().x();
        double qpY = b.p1().y() - a.p1().y();

        if (Math.abs(denom) < EPS) {
            return Optional.empty(); // parallel or collinear
        }
        double t = (qpX * sY - qpY * sX) / denom;
        double u = (qpX * rY - qpY * rX) / denom;
        if (t >= -EPS && t <= 1.0 + EPS && u >= -EPS && u <= 1.0 + EPS) {
            return Optional.of(new Point2D(a.p1().x() + t * rX, a.p1().y() + t * rY));
        }
        return Optional.empty();
    }

    public static boolean intersects(Segment2D a, Segment2D b) {
        if (intersectionPoint(a, b).isPresent()) {
            return true;
        }
        // Check collinear overlap
        return onSegment(a.p1(), b.p1(), a.p2())
                || onSegment(a.p1(), b.p2(), a.p2())
                || onSegment(b.p1(), a.p1(), b.p2())
                || onSegment(b.p1(), a.p2(), b.p2());
    }

    private static boolean onSegment(Point2D p, Point2D q, Point2D r) {
        double cross = (q.y() - p.y()) * (r.x() - q.x()) - (q.x() - p.x()) * (r.y() - q.y());
        if (Math.abs(cross) > EPS) return false;
        return q.x() >= Math.min(p.x(), r.x()) - EPS && q.x() <= Math.max(p.x(), r.x()) + EPS
                && q.y() >= Math.min(p.y(), r.y()) - EPS && q.y() <= Math.max(p.y(), r.y()) + EPS;
    }
}

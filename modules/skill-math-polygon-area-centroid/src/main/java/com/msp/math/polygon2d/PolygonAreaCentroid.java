package com.msp.math.polygon2d;

import java.util.List;
import java.util.Objects;

/**
 * Pure Java 21 simple polygon Shoelace area, centroid, and ray-casting point-in-polygon utility.
 */
public final class PolygonAreaCentroid {

    public record Point2D(double x, double y) {
    }

    private PolygonAreaCentroid() {
    }

    public static double signedArea(List<Point2D> vertices) {
        Objects.requireNonNull(vertices, "vertices must not be null");
        int n = vertices.size();
        if (n < 3) {
            return 0.0;
        }
        double sum = 0.0;
        for (int i = 0; i < n; i++) {
            Point2D a = vertices.get(i);
            Point2D b = vertices.get((i + 1) % n);
            sum += (a.x() * b.y()) - (b.x() * a.y());
        }
        return 0.5 * sum;
    }

    public static double area(List<Point2D> vertices) {
        return Math.abs(signedArea(vertices));
    }

    public static Point2D centroid(List<Point2D> vertices) {
        int n = vertices.size();
        if (n < 3) {
            throw new IllegalArgumentException("Polygon requires at least 3 vertices");
        }
        double a = signedArea(vertices);
        if (Math.abs(a) < 1e-12) {
            double avgX = vertices.stream().mapToDouble(Point2D::x).average().orElse(0.0);
            double avgY = vertices.stream().mapToDouble(Point2D::y).average().orElse(0.0);
            return new Point2D(avgX, avgY);
        }
        double cx = 0.0, cy = 0.0;
        for (int i = 0; i < n; i++) {
            Point2D p = vertices.get(i);
            Point2D q = vertices.get((i + 1) % n);
            double cross = p.x() * q.y() - q.x() * p.y();
            cx += (p.x() + q.x()) * cross;
            cy += (p.y() + q.y()) * cross;
        }
        return new Point2D(cx / (6.0 * a), cy / (6.0 * a));
    }

    public static boolean containsPoint(List<Point2D> vertices, Point2D test) {
        int n = vertices.size();
        if (n < 3) return false;
        boolean inside = false;
        for (int i = 0, j = n - 1; i < n; j = i++) {
            Point2D pi = vertices.get(i);
            Point2D pj = vertices.get(j);
            boolean intersect = ((pi.y() > test.y()) != (pj.y() > test.y()))
                    && (test.x() < (pj.x() - pi.x()) * (test.y() - pi.y()) / (pj.y() - pi.y()) + pi.x());
            if (intersect) {
                inside = !inside;
            }
        }
        return inside;
    }
}

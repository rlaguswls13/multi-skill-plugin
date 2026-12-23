package com.msp.math.convexhull;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * Pure Java 21 2D Convex Hull using Andrew's Monotone Chain algorithm in O(N log N).
 */
public final class ConvexHullAndrew2D {

    public record Point2D(double x, double y) {
    }

    private ConvexHullAndrew2D() {
    }

    public static List<Point2D> computeHull(List<Point2D> points) {
        Objects.requireNonNull(points, "points must not be null");
        List<Point2D> sorted = points.stream()
                .distinct()
                .sorted(Comparator.comparingDouble(Point2D::x).thenComparingDouble(Point2D::y))
                .toList();
        if (sorted.size() <= 1) {
            return sorted;
        }
        List<Point2D> lower = new ArrayList<>();
        for (Point2D p : sorted) {
            while (lower.size() >= 2 && cross(lower.get(lower.size() - 2), lower.get(lower.size() - 1), p) <= 0.0) {
                lower.remove(lower.size() - 1);
            }
            lower.add(p);
        }
        List<Point2D> upper = new ArrayList<>();
        for (int i = sorted.size() - 1; i >= 0; i--) {
            Point2D p = sorted.get(i);
            while (upper.size() >= 2 && cross(upper.get(upper.size() - 2), upper.get(upper.size() - 1), p) <= 0.0) {
                upper.remove(upper.size() - 1);
            }
            upper.add(p);
        }
        lower.remove(lower.size() - 1);
        upper.remove(upper.size() - 1);
        lower.addAll(upper);
        return List.copyOf(lower);
    }

    private static double cross(Point2D o, Point2D a, Point2D b) {
        return (a.x() - o.x()) * (b.y() - o.y()) - (a.y() - o.y()) * (b.x() - o.x());
    }
}

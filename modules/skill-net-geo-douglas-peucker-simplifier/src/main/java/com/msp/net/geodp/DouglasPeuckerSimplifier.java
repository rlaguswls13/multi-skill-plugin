package com.msp.net.geodp;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Ramer-Douglas-Peucker polyline simplification for 2D / GPS coordinate tracks.
 */
public final class DouglasPeuckerSimplifier {

    public record Point2D(double x, double y) {
    }

    private DouglasPeuckerSimplifier() {
    }

    public static List<Point2D> simplify(List<Point2D> points, double epsilon) {
        Objects.requireNonNull(points, "points must not be null");
        if (epsilon < 0) {
            throw new IllegalArgumentException("epsilon must be >= 0");
        }
        if (points.size() <= 2) {
            return List.copyOf(points);
        }
        boolean[] keep = new boolean[points.size()];
        keep[0] = true;
        keep[points.size() - 1] = true;
        simplifyRange(points, 0, points.size() - 1, epsilon, keep);
        List<Point2D> out = new ArrayList<>();
        for (int i = 0; i < points.size(); i++) {
            if (keep[i]) out.add(points.get(i));
        }
        return List.copyOf(out);
    }

    private static void simplifyRange(List<Point2D> pts, int start, int end, double eps, boolean[] keep) {
        if (end <= start + 1) return;
        double maxDist = -1.0;
        int index = -1;
        Point2D a = pts.get(start);
        Point2D b = pts.get(end);
        for (int i = start + 1; i < end; i++) {
            double d = perpendicularDistance(pts.get(i), a, b);
            if (d > maxDist) {
                maxDist = d;
                index = i;
            }
        }
        if (maxDist > eps && index != -1) {
            keep[index] = true;
            simplifyRange(pts, start, index, eps, keep);
            simplifyRange(pts, index, end, eps, keep);
        }
    }

    public static double perpendicularDistance(Point2D p, Point2D a, Point2D b) {
        double dx = b.x() - a.x();
        double dy = b.y() - a.y();
        double lenSq = dx * dx + dy * dy;
        if (lenSq == 0.0) {
            return Math.hypot(p.x() - a.x(), p.y() - a.y());
        }
        double t = Math.max(0.0, Math.min(1.0, ((p.x() - a.x()) * dx + (p.y() - a.y()) * dy) / lenSq));
        double projX = a.x() + t * dx;
        double projY = a.y() + t * dy;
        return Math.hypot(p.x() - projX, p.y() - projY);
    }
}

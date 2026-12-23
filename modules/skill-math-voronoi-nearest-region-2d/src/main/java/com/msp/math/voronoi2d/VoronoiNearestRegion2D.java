package com.msp.math.voronoi2d;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * Pure Java 21 2D Voronoi nearest-site region lookup and perpendicular bisector utility.
 */
public final class VoronoiNearestRegion2D {

    public record Site(String id, double x, double y) {
        public double distanceSquaredTo(double qx, double qy) {
            double dx = x - qx;
            double dy = y - qy;
            return dx * dx + dy * dy;
        }
    }

    /** Line ax + by + c = 0 representing perpendicular bisector between two Voronoi sites. */
    public record BisectorLine(double a, double b, double c) {
    }

    private final List<Site> sites;

    public VoronoiNearestRegion2D(List<Site> sites) {
        Objects.requireNonNull(sites, "sites must not be null");
        if (sites.isEmpty()) {
            throw new IllegalArgumentException("At least one site is required");
        }
        this.sites = List.copyOf(sites);
    }

    public Site nearestSite(double x, double y) {
        return sites.stream()
                .min(Comparator.comparingDouble((Site s) -> s.distanceSquaredTo(x, y)).thenComparing(Site::id))
                .orElseThrow();
    }

    public List<Site> kNearestSites(double x, double y, int k) {
        if (k <= 0) return List.of();
        return sites.stream()
                .sorted(Comparator.comparingDouble((Site s) -> s.distanceSquaredTo(x, y)).thenComparing(Site::id))
                .limit(k)
                .toList();
    }

    public static BisectorLine perpendicularBisector(Site s1, Site s2) {
        double a = s2.x() - s1.x();
        double b = s2.y() - s1.y();
        double midX = 0.5 * (s1.x() + s2.x());
        double midY = 0.5 * (s1.y() + s2.y());
        double c = -(a * midX + b * midY);
        return new BisectorLine(a, b, c);
    }
}

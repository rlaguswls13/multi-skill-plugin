package com.msp.math.voronoi2d;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class VoronoiNearestRegion2DTest {

    @Test
    void assignsQueryPointToNearestVoronoiRegion() {
        var voronoi = new VoronoiNearestRegion2D(List.of(
                new VoronoiNearestRegion2D.Site("north", 0, 10),
                new VoronoiNearestRegion2D.Site("east", 10, 0),
                new VoronoiNearestRegion2D.Site("origin", 0, 0)
        ));
        assertEquals("north", voronoi.nearestSite(1, 9).id());
        assertEquals("east", voronoi.nearestSite(8, 1).id());
    }

    @Test
    void returnsKNearestSitesInOrder() {
        var voronoi = new VoronoiNearestRegion2D(List.of(
                new VoronoiNearestRegion2D.Site("a", 0, 0),
                new VoronoiNearestRegion2D.Site("b", 5, 0),
                new VoronoiNearestRegion2D.Site("c", 20, 0)
        ));
        var top2 = voronoi.kNearestSites(1, 0, 2);
        assertEquals(List.of("a", "b"), top2.stream().map(VoronoiNearestRegion2D.Site::id).toList());
    }

    @Test
    void computesPerpendicularBisectorPassingThroughMidpoint() {
        var s1 = new VoronoiNearestRegion2D.Site("1", 0, 0);
        var s2 = new VoronoiNearestRegion2D.Site("2", 10, 0);
        var line = VoronoiNearestRegion2D.perpendicularBisector(s1, s2);
        // Midpoint (5, 0) satisfies a*x + b*y + c == 0
        assertEquals(0.0, line.a() * 5.0 + line.b() * 0.0 + line.c(), 1e-9);
    }
}

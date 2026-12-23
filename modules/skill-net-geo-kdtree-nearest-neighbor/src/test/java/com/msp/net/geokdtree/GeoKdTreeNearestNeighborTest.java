package com.msp.net.geokdtree;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class GeoKdTreeNearestNeighborTest {

    @Test
    void findsNearestAndKNearestCities() {
        var tree = new GeoKdTreeNearestNeighbor<>(List.of(
                new GeoKdTreeNearestNeighbor.GeoItem<>(37.5665, 126.9780, "Seoul"),
                new GeoKdTreeNearestNeighbor.GeoItem<>(37.4563, 126.7052, "Incheon"),
                new GeoKdTreeNearestNeighbor.GeoItem<>(35.1796, 129.0756, "Busan"),
                new GeoKdTreeNearestNeighbor.GeoItem<>(33.4996, 126.5312, "Jeju")
        ));
        var nearest = tree.nearest(37.55, 126.98).orElseThrow();
        assertEquals("Seoul", nearest.item().payload());

        var top2 = tree.kNearest(37.55, 126.98, 2);
        assertEquals(2, top2.size());
        assertEquals("Seoul", top2.get(0).item().payload());
        assertEquals("Incheon", top2.get(1).item().payload());
    }

    @Test
    void handlesEmptyTree() {
        var tree = new GeoKdTreeNearestNeighbor<String>(List.of());
        assertEquals(0, tree.size());
        assertTrue(tree.nearest(0, 0).isEmpty());
    }

    @Test
    void returnsEmptyForNonPositiveK() {
        var tree = new GeoKdTreeNearestNeighbor<>(List.of(
                new GeoKdTreeNearestNeighbor.GeoItem<>(0, 0, "Origin")));
        assertTrue(tree.kNearest(0, 0, 0).isEmpty());
    }
}

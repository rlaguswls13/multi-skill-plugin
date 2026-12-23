package com.msp.net.geortree;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class GeoRTreeSpatialIndexTest {

    @Test
    void insertsSplitsAndQueriesIntersectingBoxes() {
        var rtree = new GeoRTreeSpatialIndex<String>(3);
        for (int i = 0; i < 12; i++) {
            rtree.insert(new GeoRTreeSpatialIndex.BBox(i * 10, 0, i * 10 + 5, 5), "zone-" + i);
        }
        assertEquals(12, rtree.size());
        var hits = rtree.queryIntersects(new GeoRTreeSpatialIndex.BBox(18, 2, 32, 4));
        assertEquals(2, hits.size());
    }

    @Test
    void queriesPointContainment() {
        var rtree = new GeoRTreeSpatialIndex<String>(4);
        rtree.insert(new GeoRTreeSpatialIndex.BBox(126.9, 37.5, 127.1, 37.6), "Seoul-Center");
        rtree.insert(new GeoRTreeSpatialIndex.BBox(129.0, 35.1, 129.2, 35.2), "Busan-Center");
        var hits = rtree.queryPoint(126.98, 37.56);
        assertEquals(1, hits.size());
        assertEquals("Seoul-Center", hits.get(0).payload());
    }

    @Test
    void rejectsInvalidBBox() {
        assertThrows(IllegalArgumentException.class, () -> new GeoRTreeSpatialIndex.BBox(10, 0, 5, 5));
    }
}

package com.msp.prob.hnsw;

import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HnswVectorSearchLiteTest {

    @Test
    void findsNearestNeighborsInMultiLayerGraph() {
        var hnsw = new HnswVectorSearchLite<String>(2, 4, 16, new Random(123));
        hnsw.insert("origin", new double[]{0.0, 0.0});
        hnsw.insert("near", new double[]{0.1, 0.2});
        hnsw.insert("mid", new double[]{5.0, 5.0});
        hnsw.insert("far", new double[]{100.0, 100.0});

        var hits = hnsw.search(new double[]{0.08, 0.18}, 2);
        assertEquals(2, hits.size());
        assertEquals("near", hits.get(0).id());
        assertEquals("origin", hits.get(1).id());
    }

    @Test
    void emptyIndexReturnsEmptyList() {
        var hnsw = new HnswVectorSearchLite<String>(2, 4, 8, new Random(1));
        assertTrue(hnsw.search(new double[]{0, 0}, 3).isEmpty());
        assertEquals(0, hnsw.size());
    }

    @Test
    void rejectsInvalidDimension() {
        var hnsw = new HnswVectorSearchLite<String>(3, 4, 8, new Random(1));
        assertThrows(IllegalArgumentException.class, () -> hnsw.insert("x", new double[]{1, 2}));
    }
}

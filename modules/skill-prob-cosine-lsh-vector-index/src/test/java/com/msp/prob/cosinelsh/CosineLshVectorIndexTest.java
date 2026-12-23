package com.msp.prob.cosinelsh;

import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CosineLshVectorIndexTest {

    @Test
    void retrievesNearestCosineVector() {
        var lsh = new CosineLshVectorIndex<String>(3, 6, 8, new Random(7));
        lsh.add("v-x", new double[]{1.0, 0.05, 0.0});
        lsh.add("v-y", new double[]{0.0, 1.0, 0.0});
        lsh.add("v-z", new double[]{0.0, 0.0, 1.0});

        var top = lsh.queryTopK(new double[]{0.99, 0.1, 0.0}, 1);
        assertEquals(1, top.size());
        assertEquals("v-x", top.get(0).id());
        assertTrue(top.get(0).cosineSimilarity() > 0.99);
    }

    @Test
    void rejectsDimensionMismatch() {
        var lsh = new CosineLshVectorIndex<String>(3, 4, 2, new Random(1));
        assertThrows(IllegalArgumentException.class, () -> lsh.add("bad", new double[]{1.0, 2.0}));
    }

    @Test
    void cosineSimilarityMatchesOrthogonalAndParallelVectors() {
        assertEquals(1.0, CosineLshVectorIndex.cosineSimilarity(new double[]{2, 0}, new double[]{5, 0}), 1e-12);
        assertEquals(0.0, CosineLshVectorIndex.cosineSimilarity(new double[]{1, 0}, new double[]{0, 1}), 1e-12);
    }
}

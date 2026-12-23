package com.msp.prob.kmeans;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class KMeansPlusPlusClustererTest {

    @Test
    void separatesTwoWellDefinedClusters() {
        List<double[]> pts = List.of(
                new double[]{0.0, 0.0}, new double[]{0.2, 0.1}, new double[]{-0.1, 0.2},
                new double[]{10.0, 10.0}, new double[]{10.2, 9.8}, new double[]{9.9, 10.1}
        );
        var res = KMeansPlusPlusClusterer.fit(pts, 2, 50, new Random(42));
        assertEquals(res.assignments()[0], res.assignments()[1]);
        assertEquals(res.assignments()[0], res.assignments()[2]);
        assertEquals(res.assignments()[3], res.assignments()[4]);
        assertNotEquals(res.assignments()[0], res.assignments()[3]);
        assertTrue(res.inertia() < 1.0);
    }

    @Test
    void singleClusterCentroidEqualsMean() {
        List<double[]> pts = List.of(new double[]{2.0, 4.0}, new double[]{4.0, 8.0});
        var res = KMeansPlusPlusClusterer.fit(pts, 1, 10, new Random(1));
        assertEquals(3.0, res.centroids()[0][0], 1e-9);
        assertEquals(6.0, res.centroids()[0][1], 1e-9);
    }

    @Test
    void rejectsInvalidClusterCount() {
        assertThrows(IllegalArgumentException.class,
                () -> KMeansPlusPlusClusterer.fit(List.of(new double[]{1.0}), 2, 10, new Random(1)));
    }
}

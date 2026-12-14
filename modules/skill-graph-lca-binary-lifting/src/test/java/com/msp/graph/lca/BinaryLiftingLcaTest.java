package com.msp.graph.lca;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class BinaryLiftingLcaTest {

    @Test
    void answersLcaAndDistanceQueriesOnTree() {
        // 0 -> {1, 2}, 1 -> {3, 4}, 4 -> {5}
        var edges = List.of(new int[]{0, 1}, new int[]{0, 2}, new int[]{1, 3}, new int[]{1, 4}, new int[]{4, 5});
        var lca = new BinaryLiftingLca(6, 0, edges);

        assertEquals(1, lca.lca(3, 5));
        assertEquals(0, lca.lca(5, 2));
        assertEquals(4, lca.lca(4, 5));
        assertEquals(3, lca.distance(3, 5));
        assertEquals(4, lca.distance(5, 2));
        assertEquals(3, lca.depthOf(5));
    }

    @Test
    void handlesSingleNodeTree() {
        var lca = new BinaryLiftingLca(1, 0, List.of());
        assertEquals(0, lca.lca(0, 0));
        assertEquals(0, lca.distance(0, 0));
    }

    @Test
    void rejectsOutOfRangeNodes() {
        var lca = new BinaryLiftingLca(3, 0, List.of(new int[]{0, 1}, new int[]{1, 2}));
        assertThrows(IllegalArgumentException.class, () -> lca.lca(-1, 2));
        assertThrows(IllegalArgumentException.class, () -> lca.lca(0, 3));
    }
}

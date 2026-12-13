package com.msp.graph.hopcroftkarp;

import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class HopcroftKarpMatcherTest {

    @Test
    void findsPerfectMatchingOnBalancedBipartiteGraph() {
        BipartiteGraph<String, String> graph = new BipartiteGraph<String, String>()
                .addEdge("W1", "T1").addEdge("W1", "T2")
                .addEdge("W2", "T2").addEdge("W2", "T3")
                .addEdge("W3", "T3").addEdge("W3", "T4")
                .addEdge("W4", "T4").addEdge("W4", "T1");

        BipartiteMatchingResult<String, String> result = HopcroftKarpMatcher.findMaximumMatching(graph);

        assertEquals(4, result.matchingSize());
        assertEquals(4, result.leftToRight().size());
        assertEquals(4, result.rightToLeft().size());
        assertEquals(4, result.minimumVertexCover().size());
        verifyMatchingAndCover(graph, result);
    }

    @Test
    void reshufflesViaAugmentingPathsOnUnbalancedGraph() {
        // W1 can only do T1; W2 can do T1 or T2; W3 can do T2 or T3; W4 can only do T1
        BipartiteGraph<String, String> graph = new BipartiteGraph<String, String>()
                .addEdge("W1", "T1")
                .addEdge("W2", "T1").addEdge("W2", "T2")
                .addEdge("W3", "T2").addEdge("W3", "T3")
                .addEdge("W4", "T1");

        BipartiteMatchingResult<String, String> result = HopcroftKarpMatcher.findMaximumMatching(graph);

        assertEquals(3, result.matchingSize());
        assertEquals(3, result.minimumVertexCover().size());
        verifyMatchingAndCover(graph, result);
    }

    @Test
    void computesKonigMinimumVertexCoverExplicitly() {
        // K_{2,3} bottleneck: 2 left nodes connected to 3 right nodes -> max matching 2, min vertex cover = left 2 nodes
        BipartiteGraph<String, Integer> graph = new BipartiteGraph<String, Integer>()
                .addEdge("L1", 1).addEdge("L1", 2).addEdge("L1", 3)
                .addEdge("L2", 1).addEdge("L2", 2).addEdge("L2", 3)
                .addEdge("L3", 1);

        BipartiteMatchingResult<String, Integer> result = HopcroftKarpMatcher.findMaximumMatching(graph);
        MinimumVertexCover<String, Integer> recomputed =
                HopcroftKarpMatcher.minimumVertexCover(graph, result.leftToRight());

        assertEquals(3, result.matchingSize());
        assertEquals(result.minimumVertexCover(), recomputed);
        verifyMatchingAndCover(graph, result);
    }

    @Test
    void handlesEmptyAndIsolatedNodesGracefully() {
        BipartiteGraph<String, String> graph = new BipartiteGraph<String, String>()
                .addLeftNode("L1")
                .addLeftNode("L2")
                .addRightNode("R1");

        BipartiteMatchingResult<String, String> result = HopcroftKarpMatcher.findMaximumMatching(graph);

        assertEquals(0, result.matchingSize());
        assertTrue(result.leftToRight().isEmpty());
        assertEquals(0, result.minimumVertexCover().size());
    }

    @Test
    void scalesToLargeDeterministicSparseBipartiteGraph() {
        Random rng = new Random(42L);
        BipartiteGraph<Integer, Integer> graph = new BipartiteGraph<>();
        int n = 150;
        for (int u = 0; u < n; u++) {
            graph.addLeftNode(u);
            graph.addRightNode(u);
            for (int k = 0; k < 4; k++) {
                graph.addEdge(u, rng.nextInt(n));
            }
        }

        BipartiteMatchingResult<Integer, Integer> result = HopcroftKarpMatcher.findMaximumMatching(graph);

        assertTrue(result.matchingSize() > 100);
        assertEquals(result.matchingSize(), result.minimumVertexCover().size());
        verifyMatchingAndCover(graph, result);
    }

    @Test
    void rejectsInvalidInputs() {
        BipartiteGraph<String, String> graph = new BipartiteGraph<String, String>().addEdge("L1", "R1");

        assertThrows(IllegalArgumentException.class, () -> graph.addLeftNode(null));
        assertThrows(IllegalArgumentException.class, () -> graph.addRightNode(null));
        assertThrows(IllegalArgumentException.class, () -> graph.addEdge(null, "R1"));
        assertThrows(IllegalArgumentException.class, () -> HopcroftKarpMatcher.findMaximumMatching(null));
        assertThrows(IllegalArgumentException.class, () -> HopcroftKarpMatcher.minimumVertexCover(null, Map.of()));
        assertThrows(IllegalArgumentException.class, () -> HopcroftKarpMatcher.minimumVertexCover(graph, null));
    }

    private static <L, R> void verifyMatchingAndCover(
            BipartiteGraph<L, R> graph,
            BipartiteMatchingResult<L, R> result
    ) {
        assertEquals(result.matchingSize(), result.leftToRight().size());
        assertEquals(result.matchingSize(), result.rightToLeft().size());
        assertEquals(result.matchingSize(), result.minimumVertexCover().size());

        for (Map.Entry<L, R> entry : result.leftToRight().entrySet()) {
            assertTrue(graph.neighborsOf(entry.getKey()).contains(entry.getValue()));
            assertEquals(entry.getKey(), result.rightToLeft().get(entry.getValue()));
        }

        MinimumVertexCover<L, R> cover = result.minimumVertexCover();
        for (L left : graph.leftNodes()) {
            for (R right : graph.neighborsOf(left)) {
                assertTrue(
                        cover.leftCover().contains(left) || cover.rightCover().contains(right),
                        "Edge (" + left + ", " + right + ") is not covered by Konig minimum vertex cover"
                );
            }
        }
    }
}

package com.msp.graph.pagerank;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class PageRankSolverTest {

    @Test
    void ranksHubNodeHighestAndSumsToOne() {
        Map<String, List<String>> graph = new LinkedHashMap<>();
        graph.put("A", List.of("HUB"));
        graph.put("B", List.of("HUB"));
        graph.put("C", List.of("HUB"));
        graph.put("HUB", List.of("A"));

        var scores = PageRankSolver.compute(graph, 0.85, 100, 1e-9);
        double sum = scores.values().stream().mapToDouble(Double::doubleValue).sum();
        assertEquals(1.0, sum, 1e-6);
        assertEquals("HUB", PageRankSolver.topK(scores, 1).get(0).node());
        assertTrue(scores.get("HUB") > scores.get("A"));
    }

    @Test
    void handlesDanglingNodesWithoutMassLoss() {
        Map<String, List<String>> graph = new LinkedHashMap<>();
        graph.put("A", List.of("B"));
        graph.put("B", List.of()); // dangling
        var scores = PageRankSolver.compute(graph, 0.85, 100, 1e-9);
        double sum = scores.values().stream().mapToDouble(Double::doubleValue).sum();
        assertEquals(1.0, sum, 1e-6);
        assertTrue(scores.get("B") > scores.get("A"));
    }

    @Test
    void handlesEmptyGraphAndRejectsBadDamping() {
        assertTrue(PageRankSolver.compute(Map.of(), 0.85, 10, 1e-6).isEmpty());
        assertThrows(IllegalArgumentException.class, () -> PageRankSolver.compute(Map.of(), 1.0, 10, 1e-6));
    }
}

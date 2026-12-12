package com.msp.graph.bellmanford;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class BellmanFordSolverTest {

    @Test
    void computesShortestPathsWithNegativeWeightsAndNoNegativeCycle() {
        BellmanFordGraph<String> graph = new BellmanFordGraph<String>()
                .addDirectedEdge("S", "A", 4.0)
                .addDirectedEdge("S", "B", 5.0)
                .addDirectedEdge("A", "C", 3.0)
                .addDirectedEdge("B", "A", -2.0)
                .addDirectedEdge("C", "D", -1.5);

        BellmanFordResult<String> result = BellmanFordSolver.solve(graph, "S");

        assertFalse(result.hasNegativeCycle());
        assertTrue(result.negativeCyclePath().isEmpty());
        assertEquals(3.0, result.distanceTo("A").orElseThrow(), 1e-9);
        assertEquals(4.5, result.distanceTo("D").orElseThrow(), 1e-9);
        assertEquals(List.of("S", "B", "A", "C", "D"), result.shortestPathTo("D").orElseThrow());
    }

    @Test
    void detectsAndExtractsReachableNegativeWeightCycle() {
        // Currency arbitrage loop: USD -> EUR -> JPY -> USD with net negative log-cost
        BellmanFordGraph<String> fx = new BellmanFordGraph<String>()
                .addDirectedEdge("START", "USD", 0.0)
                .addDirectedEdge("USD", "EUR", -0.5)
                .addDirectedEdge("EUR", "JPY", -0.4)
                .addDirectedEdge("JPY", "USD", 0.2);

        BellmanFordResult<String> result = BellmanFordSolver.solve(fx, "START");

        assertTrue(result.hasNegativeCycle());
        List<String> cycle = result.negativeCyclePath();
        assertEquals(4, cycle.size());
        assertEquals(cycle.get(0), cycle.get(cycle.size() - 1));
        assertTrue(cycle.containsAll(List.of("USD", "EUR", "JPY")));
        assertTrue(result.distanceTo("EUR").isEmpty());
        assertTrue(result.shortestPathTo("EUR").isEmpty());
    }

    @Test
    void ignoresNegativeCycleUnreachableFromSource() {
        BellmanFordGraph<String> graph = new BellmanFordGraph<String>()
                .addDirectedEdge("A", "B", 2.0)
                .addDirectedEdge("X", "Y", -5.0)
                .addDirectedEdge("Y", "X", -5.0);

        BellmanFordResult<String> result = BellmanFordSolver.solve(graph, "A");

        assertFalse(result.hasNegativeCycle());
        assertEquals(2.0, result.distanceTo("B").orElseThrow(), 1e-9);
        assertTrue(result.distanceTo("X").isEmpty());
    }

    @Test
    void handlesUnreachableTargetsAndSourceSelfPath() {
        BellmanFordGraph<String> graph = new BellmanFordGraph<String>()
                .addDirectedEdge("A", "B", 3.0)
                .addNode("ISOLATED");

        BellmanFordResult<String> result = BellmanFordSolver.solve(graph, "A");

        assertFalse(result.hasNegativeCycle());
        assertEquals(0.0, result.distanceTo("A").orElseThrow(), 1e-9);
        assertEquals(List.of("A"), result.shortestPathTo("A").orElseThrow());
        assertTrue(result.distanceTo("ISOLATED").isEmpty());
        assertTrue(result.shortestPathTo("ISOLATED").isEmpty());
    }

    @Test
    void detectsNegativeSelfLoop() {
        BellmanFordGraph<String> graph = new BellmanFordGraph<String>()
                .addDirectedEdge("A", "A", -1.0);

        BellmanFordResult<String> result = BellmanFordSolver.solve(graph, "A");

        assertTrue(result.hasNegativeCycle());
        assertEquals(List.of("A", "A"), result.negativeCyclePath());
    }

    @Test
    void rejectsUnknownSourceNonFiniteWeightAndNulls() {
        BellmanFordGraph<String> graph = new BellmanFordGraph<String>().addNode("A");

        assertThrows(IllegalArgumentException.class, () -> BellmanFordSolver.solve(graph, "MISSING"));
        assertThrows(IllegalArgumentException.class, () -> graph.addDirectedEdge("A", "B", Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> graph.addDirectedEdge("A", "B", Double.NEGATIVE_INFINITY));
        assertThrows(NullPointerException.class, () -> BellmanFordSolver.solve(null, "A"));
    }
}

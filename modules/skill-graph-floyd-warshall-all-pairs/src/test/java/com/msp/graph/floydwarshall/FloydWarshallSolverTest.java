package com.msp.graph.floydwarshall;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class FloydWarshallSolverTest {

    @Test
    void computesAllPairsDistanceMatrixAndReconstructsPaths() {
        FloydWarshallGraph<String> graph = new FloydWarshallGraph<String>()
                .addDirectedEdge("A", "B", 3.0)
                .addDirectedEdge("B", "C", 2.0)
                .addDirectedEdge("A", "C", 10.0)
                .addDirectedEdge("C", "D", 1.0)
                .addDirectedEdge("D", "A", 4.0);

        FloydWarshallResult<String> result = FloydWarshallSolver.solve(graph);

        assertFalse(result.hasNegativeCycle());
        assertEquals(6.0, result.distance("A", "D").orElseThrow(), 1e-9);
        assertEquals(List.of("A", "B", "C", "D"), result.shortestPath("A", "D").orElseThrow());
        assertEquals(7.0, result.distance("D", "B").orElseThrow(), 1e-9);
        assertEquals(List.of("D", "A", "B"), result.shortestPath("D", "B").orElseThrow());

        double[][] matrix = result.distanceMatrix();
        assertEquals(4, matrix.length);
        assertEquals(0.0, matrix[0][0], 1e-9);
        assertEquals(5.0, matrix[0][2], 1e-9);
    }

    @Test
    void supportsNegativeEdgeWeightsWithoutNegativeCycle() {
        FloydWarshallGraph<String> graph = new FloydWarshallGraph<String>()
                .addDirectedEdge("A", "B", 6.0)
                .addDirectedEdge("A", "C", 2.0)
                .addDirectedEdge("C", "B", -3.0)
                .addDirectedEdge("B", "D", 4.0);

        FloydWarshallResult<String> result = FloydWarshallSolver.solve(graph);

        assertFalse(result.hasNegativeCycle());
        assertEquals(-1.0, result.distance("A", "B").orElseThrow(), 1e-9);
        assertEquals(3.0, result.distance("A", "D").orElseThrow(), 1e-9);
        assertEquals(List.of("A", "C", "B", "D"), result.shortestPath("A", "D").orElseThrow());
    }

    @Test
    void detectsNegativeCycleViaDiagonalAndBlocksAffectedPaths() {
        FloydWarshallGraph<String> graph = new FloydWarshallGraph<String>()
                .addDirectedEdge("A", "B", 1.0)
                .addDirectedEdge("B", "C", -3.0)
                .addDirectedEdge("C", "A", 1.0)
                .addDirectedEdge("X", "Y", 5.0);

        FloydWarshallResult<String> result = FloydWarshallSolver.solve(graph);

        assertTrue(result.hasNegativeCycle());
        assertEquals(Set.of("A", "B", "C"), result.negativeCycleNodes());
        assertTrue(result.shortestPath("A", "C").isEmpty());
        assertTrue(result.distance("A", "C").isEmpty());
        // Unaffected component remains valid
        assertEquals(5.0, result.distance("X", "Y").orElseThrow(), 1e-9);
        assertEquals(List.of("X", "Y"), result.shortestPath("X", "Y").orElseThrow());
    }

    @Test
    void handlesDisconnectedComponentsAndUnknownNodes() {
        FloydWarshallGraph<String> graph = new FloydWarshallGraph<String>()
                .addDirectedEdge("A", "B", 2.0)
                .addNode("C");

        FloydWarshallResult<String> result = FloydWarshallSolver.solve(graph);

        assertTrue(result.distance("A", "C").isEmpty());
        assertTrue(result.shortestPath("A", "C").isEmpty());
        assertTrue(result.distance("A", "UNKNOWN").isEmpty());
        assertTrue(Double.isInfinite(result.distanceMatrix()[0][2]));
    }

    @Test
    void handlesParallelEdgesAndSelfPaths() {
        FloydWarshallGraph<String> graph = new FloydWarshallGraph<String>()
                .addDirectedEdge("A", "B", 10.0)
                .addDirectedEdge("A", "B", 2.5)
                .addDirectedEdge("A", "B", 7.0);

        FloydWarshallResult<String> result = FloydWarshallSolver.solve(graph);

        assertEquals(2.5, result.distance("A", "B").orElseThrow(), 1e-9);
        assertEquals(0.0, result.distance("A", "A").orElseThrow(), 1e-9);
        assertEquals(List.of("A"), result.shortestPath("A", "A").orElseThrow());
    }

    @Test
    void handlesEmptyGraphAndRejectsInvalidInputs() {
        FloydWarshallResult<String> empty = FloydWarshallSolver.solve(new FloydWarshallGraph<>());
        assertFalse(empty.hasNegativeCycle());
        assertTrue(empty.nodes().isEmpty());
        assertEquals(0, empty.distanceMatrix().length);

        FloydWarshallGraph<String> g = new FloydWarshallGraph<>();
        assertThrows(IllegalArgumentException.class, () -> g.addDirectedEdge("A", "B", Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> g.addDirectedEdge("A", "B", Double.POSITIVE_INFINITY));
        assertThrows(NullPointerException.class, () -> FloydWarshallSolver.solve(null));
    }
}

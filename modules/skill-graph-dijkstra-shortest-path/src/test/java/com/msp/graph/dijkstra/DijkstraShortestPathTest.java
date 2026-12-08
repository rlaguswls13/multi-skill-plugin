package com.msp.graph.dijkstra;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class DijkstraShortestPathTest {

    @Test
    void findsCheaperMultiHopDirectedShortestPath() {
        WeightedGraph<String> graph = new WeightedGraph<String>()
                .addDirectedEdge("A", "B", 2.0)
                .addDirectedEdge("B", "C", 3.0)
                .addDirectedEdge("A", "C", 10.0)
                .addDirectedEdge("C", "D", 1.5);

        Optional<PathResult<String>> result = DijkstraShortestPath.shortestPath(graph, "A", "D");

        assertTrue(result.isPresent());
        assertEquals(List.of("A", "B", "C", "D"), result.get().nodes());
        assertEquals(6.5, result.get().totalCost(), 1e-9);
        assertEquals(3, result.get().hopCount());
    }

    @Test
    void supportsUndirectedSymmetricRouting() {
        WeightedGraph<String> graph = new WeightedGraph<String>()
                .addUndirectedEdge("Seoul", "Daejeon", 140.0)
                .addUndirectedEdge("Daejeon", "Busan", 200.0)
                .addUndirectedEdge("Seoul", "Busan", 400.0);

        PathResult<String> forward = DijkstraShortestPath.shortestPath(graph, "Seoul", "Busan").orElseThrow();
        PathResult<String> backward = DijkstraShortestPath.shortestPath(graph, "Busan", "Seoul").orElseThrow();

        assertEquals(List.of("Seoul", "Daejeon", "Busan"), forward.nodes());
        assertEquals(340.0, forward.totalCost(), 1e-9);
        assertEquals(List.of("Busan", "Daejeon", "Seoul"), backward.nodes());
        assertEquals(340.0, backward.totalCost(), 1e-9);
    }

    @Test
    void shortestPathsFromReturnsAllReachableNodesAndOmitsUnreachable() {
        WeightedGraph<String> graph = new WeightedGraph<String>()
                .addDirectedEdge("S", "A", 4.0)
                .addDirectedEdge("S", "B", 1.0)
                .addDirectedEdge("B", "A", 2.0)
                .addDirectedEdge("A", "C", 5.0)
                .addNode("Isolated");

        Map<String, PathResult<String>> paths = DijkstraShortestPath.shortestPathsFrom(graph, "S");

        assertEquals(4, paths.size());
        assertEquals(0.0, paths.get("S").totalCost(), 1e-9);
        assertEquals(List.of("S", "B", "A"), paths.get("A").nodes());
        assertEquals(3.0, paths.get("A").totalCost(), 1e-9);
        assertEquals(8.0, paths.get("C").totalCost(), 1e-9);
        assertFalse(paths.containsKey("Isolated"));
    }

    @Test
    void handlesUnreachableTargetAndStartEqualsTarget() {
        WeightedGraph<String> graph = new WeightedGraph<String>()
                .addDirectedEdge("A", "B", 5.0)
                .addNode("Z");

        assertTrue(DijkstraShortestPath.shortestPath(graph, "A", "Z").isEmpty());
        assertTrue(DijkstraShortestPath.shortestPath(graph, "Unknown", "A").isEmpty());

        PathResult<String> self = DijkstraShortestPath.shortestPath(graph, "A", "A").orElseThrow();
        assertEquals(List.of("A"), self.nodes());
        assertEquals(0.0, self.totalCost(), 1e-9);
        assertEquals(0, self.hopCount());
    }

    @Test
    void rejectsNegativeNaNAndInfiniteWeights() {
        WeightedGraph<String> graph = new WeightedGraph<>();

        assertThrows(IllegalArgumentException.class, () -> graph.addDirectedEdge("A", "B", -0.1));
        assertThrows(IllegalArgumentException.class, () -> graph.addUndirectedEdge("A", "B", -5.0));
        assertThrows(IllegalArgumentException.class, () -> graph.addDirectedEdge("A", "B", Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> graph.addDirectedEdge("A", "B", Double.POSITIVE_INFINITY));
    }

    @Test
    void handlesZeroWeightEdgesAndCyclesWithoutLooping() {
        WeightedGraph<Integer> graph = new WeightedGraph<Integer>()
                .addDirectedEdge(1, 2, 0.0)
                .addDirectedEdge(2, 1, 0.0)
                .addDirectedEdge(2, 3, 0.0)
                .addDirectedEdge(3, 4, 2.5);

        PathResult<Integer> result = DijkstraShortestPath.shortestPath(graph, 1, 4).orElseThrow();
        assertEquals(List.of(1, 2, 3, 4), result.nodes());
        assertEquals(2.5, result.totalCost(), 1e-9);
    }
}

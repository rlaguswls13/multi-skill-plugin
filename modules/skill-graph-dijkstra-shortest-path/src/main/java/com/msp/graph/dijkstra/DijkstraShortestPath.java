package com.msp.graph.dijkstra;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.PriorityQueue;

/**
 * Dijkstra's shortest-path solver for weighted directed and undirected graphs with non-negative weights.
 *
 * <p>Complexity: {@code O((V + E) log V)} using a binary min-heap ({@link PriorityQueue}).
 */
public final class DijkstraShortestPath {

    private DijkstraShortestPath() {
    }

    /**
     * Computes the minimum-cost path from {@code start} to {@code target}.
     *
     * @param graph  weighted graph
     * @param start  start node
     * @param target destination node
     * @param <T>    node type
     * @return shortest path if {@code target} is reachable from {@code start}, otherwise {@link Optional#empty()}
     */
    public static <T> Optional<PathResult<T>> shortestPath(WeightedGraph<T> graph, T start, T target) {
        Objects.requireNonNull(graph, "Graph must not be null");
        Objects.requireNonNull(start, "Start node must not be null");
        Objects.requireNonNull(target, "Target node must not be null");

        if (!graph.containsNode(start) || !graph.containsNode(target)) {
            return Optional.empty();
        }
        if (start.equals(target)) {
            return Optional.of(new PathResult<>(List.of(start), 0.0));
        }

        SearchState<T> state = runDijkstra(graph, start, target);
        Double bestCost = state.distances.get(target);
        if (bestCost == null) {
            return Optional.empty();
        }
        return Optional.of(new PathResult<>(reconstructPath(state.previous, start, target), bestCost));
    }

    /**
     * Computes shortest paths from {@code start} to every reachable node in {@code graph}.
     *
     * @param graph weighted graph
     * @param start source node
     * @param <T>   node type
     * @return unmodifiable map from each reachable node to its {@link PathResult}
     */
    public static <T> Map<T, PathResult<T>> shortestPathsFrom(WeightedGraph<T> graph, T start) {
        Objects.requireNonNull(graph, "Graph must not be null");
        Objects.requireNonNull(start, "Start node must not be null");

        if (!graph.containsNode(start)) {
            return Map.of();
        }

        SearchState<T> state = runDijkstra(graph, start, null);
        Map<T, PathResult<T>> results = new LinkedHashMap<>();
        for (Map.Entry<T, Double> entry : state.distances.entrySet()) {
            T node = entry.getKey();
            List<T> path = reconstructPath(state.previous, start, node);
            results.put(node, new PathResult<>(path, entry.getValue()));
        }
        return Collections.unmodifiableMap(results);
    }

    private static <T> SearchState<T> runDijkstra(WeightedGraph<T> graph, T start, T earlyStopTarget) {
        Map<T, Double> distances = new LinkedHashMap<>();
        Map<T, T> previous = new HashMap<>();
        PriorityQueue<NodeDistance<T>> pq = new PriorityQueue<>(Comparator.comparingDouble(NodeDistance::distance));

        distances.put(start, 0.0);
        pq.add(new NodeDistance<>(start, 0.0));

        while (!pq.isEmpty()) {
            NodeDistance<T> current = pq.poll();
            Double knownBest = distances.get(current.node());
            if (knownBest == null || current.distance() > knownBest) {
                continue;
            }
            if (earlyStopTarget != null && current.node().equals(earlyStopTarget)) {
                break;
            }

            for (Edge<T> edge : graph.edgesFrom(current.node())) {
                double candidateDist = current.distance() + edge.weight();
                Double existingDist = distances.get(edge.target());
                if (existingDist == null || candidateDist < existingDist) {
                    distances.put(edge.target(), candidateDist);
                    previous.put(edge.target(), current.node());
                    pq.add(new NodeDistance<>(edge.target(), candidateDist));
                }
            }
        }
        return new SearchState<>(distances, previous);
    }

    private static <T> List<T> reconstructPath(Map<T, T> previous, T start, T target) {
        List<T> reversed = new ArrayList<>();
        T cursor = target;
        while (cursor != null) {
            reversed.add(cursor);
            if (cursor.equals(start)) {
                break;
            }
            cursor = previous.get(cursor);
        }
        Collections.reverse(reversed);
        return reversed;
    }

    private record NodeDistance<T>(T node, double distance) {
    }

    private record SearchState<T>(Map<T, Double> distances, Map<T, T> previous) {
    }
}

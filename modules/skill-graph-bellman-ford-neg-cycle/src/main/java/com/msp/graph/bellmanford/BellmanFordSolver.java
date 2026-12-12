package com.msp.graph.bellmanford;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Pure Java 21 Bellman-Ford shortest-path solver supporting negative edge weights
 * and explicit negative-weight cycle extraction in {@code O(V * E)} time.
 */
public final class BellmanFordSolver {

    private BellmanFordSolver() {
    }

    /**
     * Runs Bellman-Ford from {@code source} on {@code graph}.
     *
     * @param graph  directed weighted graph (negative weights allowed)
     * @param source starting node (must exist in {@code graph})
     * @param <T>    node identifier type
     * @return {@link BellmanFordResult} containing shortest paths or the detected negative cycle
     * @throws IllegalArgumentException if {@code source} is not in {@code graph}
     */
    public static <T> BellmanFordResult<T> solve(BellmanFordGraph<T> graph, T source) {
        Objects.requireNonNull(graph, "Graph must not be null");
        Objects.requireNonNull(source, "Source node must not be null");
        if (!graph.containsNode(source)) {
            throw new IllegalArgumentException("Source node does not exist in graph: " + source);
        }

        int nodeCount = graph.nodes().size();
        List<DirectedWeightedEdge<T>> edges = graph.edges();

        Map<T, Double> distances = new LinkedHashMap<>();
        Map<T, T> predecessors = new HashMap<>();
        distances.put(source, 0.0);

        // Relax all edges up to (V - 1) times with early termination
        for (int i = 0; i < nodeCount - 1; i++) {
            boolean relaxed = false;
            for (DirectedWeightedEdge<T> edge : edges) {
                Double distFrom = distances.get(edge.from());
                if (distFrom == null) {
                    continue;
                }
                double candidate = distFrom + edge.weight();
                Double distTo = distances.get(edge.to());
                if (distTo == null || candidate < distTo) {
                    distances.put(edge.to(), candidate);
                    predecessors.put(edge.to(), edge.from());
                    relaxed = true;
                }
            }
            if (!relaxed) {
                break;
            }
        }

        // V-th pass: detect any reachable negative-weight cycle
        T cycleEntry = null;
        for (DirectedWeightedEdge<T> edge : edges) {
            Double distFrom = distances.get(edge.from());
            if (distFrom == null) {
                continue;
            }
            double candidate = distFrom + edge.weight();
            Double distTo = distances.get(edge.to());
            if (distTo == null || candidate < distTo) {
                predecessors.put(edge.to(), edge.from());
                cycleEntry = edge.to();
                break;
            }
        }

        if (cycleEntry != null) {
            List<T> cyclePath = extractCycle(cycleEntry, predecessors, nodeCount);
            return BellmanFordResult.negativeCycle(source, cyclePath);
        }

        return BellmanFordResult.solved(source, distances, predecessors);
    }

    private static <T> List<T> extractCycle(T entry, Map<T, T> predecessors, int nodeCount) {
        // Walk back V steps to guarantee landing inside the cycle itself
        T cursor = entry;
        for (int i = 0; i < nodeCount; i++) {
            cursor = predecessors.get(cursor);
        }

        T cycleStart = cursor;
        List<T> cycle = new ArrayList<>();
        cycle.add(cycleStart);
        cursor = predecessors.get(cycleStart);
        while (!cursor.equals(cycleStart)) {
            cycle.add(cursor);
            cursor = predecessors.get(cursor);
        }
        cycle.add(cycleStart);
        Collections.reverse(cycle);
        return cycle;
    }
}

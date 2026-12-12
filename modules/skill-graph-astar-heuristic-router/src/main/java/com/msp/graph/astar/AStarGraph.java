package com.msp.graph.astar;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Generic weighted graph for A* heuristic shortest-path routing.
 *
 * @param <T> node identifier type (must properly implement {@code equals} and {@code hashCode})
 */
public final class AStarGraph<T> {

    private final Map<T, List<AStarEdge<T>>> adjacency = new LinkedHashMap<>();

    public AStarGraph<T> addNode(T node) {
        Objects.requireNonNull(node, "Node must not be null");
        adjacency.computeIfAbsent(node, ignored -> new ArrayList<>());
        return this;
    }

    public AStarGraph<T> addDirectedEdge(T from, T to, double weight) {
        Objects.requireNonNull(from, "Source node must not be null");
        Objects.requireNonNull(to, "Destination node must not be null");
        AStarEdge<T> edge = new AStarEdge<>(to, weight);
        adjacency.computeIfAbsent(from, ignored -> new ArrayList<>()).add(edge);
        adjacency.computeIfAbsent(to, ignored -> new ArrayList<>());
        return this;
    }

    public AStarGraph<T> addUndirectedEdge(T nodeA, T nodeB, double weight) {
        addDirectedEdge(nodeA, nodeB, weight);
        if (!nodeA.equals(nodeB)) {
            addDirectedEdge(nodeB, nodeA, weight);
        }
        return this;
    }

    public boolean containsNode(T node) {
        return node != null && adjacency.containsKey(node);
    }

    public Set<T> nodes() {
        return Collections.unmodifiableSet(adjacency.keySet());
    }

    public List<AStarEdge<T>> edgesFrom(T node) {
        List<AStarEdge<T>> edges = adjacency.get(node);
        return edges == null ? List.of() : Collections.unmodifiableList(edges);
    }
}

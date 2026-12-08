package com.msp.graph.dijkstra;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Generic weighted graph supporting both directed and undirected edges with non-negative weights.
 *
 * @param <T> node identifier type (must properly implement {@code equals} and {@code hashCode})
 */
public final class WeightedGraph<T> {

    private final Map<T, List<Edge<T>>> adjacency = new LinkedHashMap<>();

    /**
     * Ensures {@code node} exists in the graph.
     *
     * @param node node to add
     * @return this graph for fluent chaining
     */
    public WeightedGraph<T> addNode(T node) {
        Objects.requireNonNull(node, "Node must not be null");
        adjacency.computeIfAbsent(node, ignored -> new ArrayList<>());
        return this;
    }

    /**
     * Adds a directed weighted edge {@code from -> to}.
     *
     * @param from   source node
     * @param to     destination node
     * @param weight finite non-negative edge cost
     * @return this graph for fluent chaining
     */
    public WeightedGraph<T> addDirectedEdge(T from, T to, double weight) {
        Objects.requireNonNull(from, "Source node must not be null");
        Objects.requireNonNull(to, "Destination node must not be null");
        Edge<T> edge = new Edge<>(to, weight);
        adjacency.computeIfAbsent(from, ignored -> new ArrayList<>()).add(edge);
        adjacency.computeIfAbsent(to, ignored -> new ArrayList<>());
        return this;
    }

    /**
     * Adds an undirected weighted edge between {@code nodeA} and {@code nodeB}
     * (equivalent to two directed edges of identical weight).
     *
     * @param nodeA  first endpoint
     * @param nodeB  second endpoint
     * @param weight finite non-negative edge cost
     * @return this graph for fluent chaining
     */
    public WeightedGraph<T> addUndirectedEdge(T nodeA, T nodeB, double weight) {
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

    public List<Edge<T>> edgesFrom(T node) {
        List<Edge<T>> edges = adjacency.get(node);
        return edges == null ? List.of() : Collections.unmodifiableList(edges);
    }
}

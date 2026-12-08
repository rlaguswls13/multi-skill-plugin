package com.msp.graph.toposort;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Simple directed graph for dependency ordering and topological sorting.
 *
 * <p>Edge {@code from -> to} denotes that {@code from} must appear before {@code to}
 * (equivalently, {@code to} depends on {@code from}). Duplicate parallel edges are ignored.
 *
 * @param <T> node identifier type
 */
public final class DirectedGraph<T> {

    private final Map<T, Set<T>> adjacency = new LinkedHashMap<>();

    /**
     * Ensures {@code node} is registered in the graph.
     */
    public DirectedGraph<T> addNode(T node) {
        Objects.requireNonNull(node, "Node must not be null");
        adjacency.computeIfAbsent(node, ignored -> new LinkedHashSet<>());
        return this;
    }

    /**
     * Adds a directed precedence edge {@code from -> to} ({@code from} must precede {@code to}).
     */
    public DirectedGraph<T> addEdge(T from, T to) {
        Objects.requireNonNull(from, "Source node must not be null");
        Objects.requireNonNull(to, "Destination node must not be null");
        adjacency.computeIfAbsent(from, ignored -> new LinkedHashSet<>()).add(to);
        adjacency.computeIfAbsent(to, ignored -> new LinkedHashSet<>());
        return this;
    }

    /**
     * Expresses that {@code task} depends on {@code prerequisite}
     * (equivalent to {@code addEdge(prerequisite, task)}).
     */
    public DirectedGraph<T> addDependency(T task, T prerequisite) {
        return addEdge(prerequisite, task);
    }

    public Set<T> nodes() {
        return Collections.unmodifiableSet(adjacency.keySet());
    }

    public Set<T> neighborsOf(T node) {
        Set<T> neighbors = adjacency.get(node);
        return neighbors == null ? Set.of() : Collections.unmodifiableSet(neighbors);
    }
}

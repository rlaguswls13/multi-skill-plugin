package com.msp.graph.dinic;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Directed capacitated flow network for {@link DinicMaxFlowSolver}.
 *
 * <p>Preserves insertion order of vertices and edges for deterministic results.
 * Parallel edges between the same pair of vertices are supported.
 *
 * @param <T> vertex identifier type
 */
public final class FlowNetwork<T> {

    record EdgeSpec<T>(T from, T to, double capacity) {
    }

    private final Set<T> nodes = new LinkedHashSet<>();
    private final List<EdgeSpec<T>> edges = new ArrayList<>();

    public FlowNetwork<T> addNode(T node) {
        if (node == null) {
            throw new IllegalArgumentException("node must not be null");
        }
        nodes.add(node);
        return this;
    }

    /**
     * Adds a directed edge with non-negative finite capacity.
     */
    public FlowNetwork<T> addEdge(T from, T to, double capacity) {
        if (from == null || to == null) {
            throw new IllegalArgumentException("edge endpoints must not be null");
        }
        if (!Double.isFinite(capacity) || capacity < 0.0) {
            throw new IllegalArgumentException("capacity must be finite and >= 0: " + capacity);
        }
        nodes.add(from);
        nodes.add(to);
        edges.add(new EdgeSpec<>(from, to, capacity));
        return this;
    }

    /**
     * Adds an undirected capacitated link as two opposite directed edges of equal capacity.
     */
    public FlowNetwork<T> addUndirectedEdge(T u, T v, double capacity) {
        addEdge(u, v, capacity);
        addEdge(v, u, capacity);
        return this;
    }

    public Set<T> nodes() {
        return Collections.unmodifiableSet(nodes);
    }

    List<EdgeSpec<T>> edgeSpecs() {
        return Collections.unmodifiableList(edges);
    }
}

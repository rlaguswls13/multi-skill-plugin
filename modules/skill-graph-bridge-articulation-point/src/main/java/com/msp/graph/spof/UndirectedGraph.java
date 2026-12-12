package com.msp.graph.spof;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Generic undirected graph (supporting parallel edges) for single-point-of-failure (SPOF) analysis.
 *
 * @param <T> node identifier type (must properly implement {@code equals} and {@code hashCode})
 */
public final class UndirectedGraph<T> {

    private final Set<T> nodes = new LinkedHashSet<>();
    private final List<UndirectedEdge<T>> edges = new ArrayList<>();

    public UndirectedGraph<T> addNode(T node) {
        Objects.requireNonNull(node, "Node must not be null");
        nodes.add(node);
        return this;
    }

    public UndirectedGraph<T> addEdge(T u, T v) {
        UndirectedEdge<T> edge = new UndirectedEdge<>(u, v);
        nodes.add(u);
        nodes.add(v);
        edges.add(edge);
        return this;
    }

    public boolean containsNode(T node) {
        return node != null && nodes.contains(node);
    }

    public Set<T> nodes() {
        return Collections.unmodifiableSet(nodes);
    }

    public List<UndirectedEdge<T>> edges() {
        return Collections.unmodifiableList(edges);
    }
}

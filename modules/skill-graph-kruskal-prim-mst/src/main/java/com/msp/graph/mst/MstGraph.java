package com.msp.graph.mst;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Generic undirected weighted graph for Kruskal and Prim Minimum Spanning Tree (MST) solvers.
 *
 * @param <T> node identifier type (must properly implement {@code equals} and {@code hashCode})
 */
public final class MstGraph<T> {

    private final Set<T> nodes = new LinkedHashSet<>();
    private final List<MstEdge<T>> edges = new ArrayList<>();

    public MstGraph<T> addNode(T node) {
        Objects.requireNonNull(node, "Node must not be null");
        nodes.add(node);
        return this;
    }

    public MstGraph<T> addEdge(T u, T v, double weight) {
        MstEdge<T> edge = new MstEdge<>(u, v, weight);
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

    public List<MstEdge<T>> edges() {
        return Collections.unmodifiableList(edges);
    }
}

package com.msp.graph.bellmanford;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Generic directed weighted graph supporting negative edge weights for Bellman-Ford analysis.
 *
 * @param <T> node identifier type (must properly implement {@code equals} and {@code hashCode})
 */
public final class BellmanFordGraph<T> {

    private final Set<T> nodes = new LinkedHashSet<>();
    private final List<DirectedWeightedEdge<T>> edges = new ArrayList<>();

    public BellmanFordGraph<T> addNode(T node) {
        Objects.requireNonNull(node, "Node must not be null");
        nodes.add(node);
        return this;
    }

    public BellmanFordGraph<T> addDirectedEdge(T from, T to, double weight) {
        DirectedWeightedEdge<T> edge = new DirectedWeightedEdge<>(from, to, weight);
        nodes.add(from);
        nodes.add(to);
        edges.add(edge);
        return this;
    }

    public boolean containsNode(T node) {
        return node != null && nodes.contains(node);
    }

    public Set<T> nodes() {
        return Collections.unmodifiableSet(nodes);
    }

    public List<DirectedWeightedEdge<T>> edges() {
        return Collections.unmodifiableList(edges);
    }
}

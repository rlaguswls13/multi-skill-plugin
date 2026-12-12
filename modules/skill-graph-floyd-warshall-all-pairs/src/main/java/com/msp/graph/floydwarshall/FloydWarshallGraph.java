package com.msp.graph.floydwarshall;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Generic weighted graph (directed or undirected, negative weights allowed) for Floyd-Warshall
 * all-pairs shortest-path computation.
 *
 * @param <T> node identifier type (must properly implement {@code equals} and {@code hashCode})
 */
public final class FloydWarshallGraph<T> {

    public record Edge<T>(T from, T to, double weight) {
        public Edge {
            Objects.requireNonNull(from, "Source node must not be null");
            Objects.requireNonNull(to, "Destination node must not be null");
            if (!Double.isFinite(weight)) {
                throw new IllegalArgumentException("Edge weight must be finite, got: " + weight);
            }
        }
    }

    private final Set<T> nodes = new LinkedHashSet<>();
    private final List<Edge<T>> edges = new ArrayList<>();

    public FloydWarshallGraph<T> addNode(T node) {
        Objects.requireNonNull(node, "Node must not be null");
        nodes.add(node);
        return this;
    }

    public FloydWarshallGraph<T> addDirectedEdge(T from, T to, double weight) {
        Edge<T> edge = new Edge<>(from, to, weight);
        nodes.add(from);
        nodes.add(to);
        edges.add(edge);
        return this;
    }

    public FloydWarshallGraph<T> addUndirectedEdge(T nodeA, T nodeB, double weight) {
        addDirectedEdge(nodeA, nodeB, weight);
        if (!nodeA.equals(nodeB)) {
            addDirectedEdge(nodeB, nodeA, weight);
        }
        return this;
    }

    public boolean containsNode(T node) {
        return node != null && nodes.contains(node);
    }

    public Set<T> nodes() {
        return Collections.unmodifiableSet(nodes);
    }

    public List<Edge<T>> edges() {
        return Collections.unmodifiableList(edges);
    }
}

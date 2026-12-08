package com.msp.graph.dijkstra;

import java.util.Objects;

/**
 * Immutable directed weighted edge targeting a destination node with a non-negative finite weight.
 *
 * @param target destination node (non-null)
 * @param weight edge traversal cost (finite and {@code >= 0.0})
 * @param <T>    node identifier type
 */
public record Edge<T>(T target, double weight) {

    public Edge {
        Objects.requireNonNull(target, "Edge target must not be null");
        if (!Double.isFinite(weight) || weight < 0.0) {
            throw new IllegalArgumentException(
                    "Edge weight must be finite and non-negative, got: " + weight);
        }
    }
}

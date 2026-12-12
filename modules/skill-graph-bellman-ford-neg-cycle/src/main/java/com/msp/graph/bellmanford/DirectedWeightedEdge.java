package com.msp.graph.bellmanford;

import java.util.Objects;

/**
 * Immutable directed weighted edge allowing positive, zero, or negative finite weights.
 *
 * @param from   source node
 * @param to     destination node
 * @param weight finite edge cost (may be negative)
 * @param <T>    node identifier type
 */
public record DirectedWeightedEdge<T>(T from, T to, double weight) {

    public DirectedWeightedEdge {
        Objects.requireNonNull(from, "Source node must not be null");
        Objects.requireNonNull(to, "Destination node must not be null");
        if (!Double.isFinite(weight)) {
            throw new IllegalArgumentException("Edge weight must be finite, got: " + weight);
        }
    }
}

package com.msp.graph.astar;

import java.util.Objects;

/**
 * Immutable directed weighted edge pointing to {@code target} with a finite non-negative cost.
 *
 * @param target destination node
 * @param weight finite non-negative edge cost
 * @param <T>    node identifier type
 */
public record AStarEdge<T>(T target, double weight) {

    public AStarEdge {
        Objects.requireNonNull(target, "Target node must not be null");
        if (!Double.isFinite(weight) || weight < 0.0) {
            throw new IllegalArgumentException(
                    "Edge weight must be finite and non-negative, got: " + weight);
        }
    }
}

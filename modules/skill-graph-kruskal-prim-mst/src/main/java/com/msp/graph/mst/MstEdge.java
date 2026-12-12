package com.msp.graph.mst;

import java.util.Objects;

/**
 * Immutable undirected weighted edge for Minimum Spanning Tree (MST) computation.
 *
 * @param u      first endpoint
 * @param v      second endpoint
 * @param weight finite edge weight (may be positive, zero, or negative)
 * @param <T>    node identifier type
 */
public record MstEdge<T>(T u, T v, double weight) {

    public MstEdge {
        Objects.requireNonNull(u, "Endpoint u must not be null");
        Objects.requireNonNull(v, "Endpoint v must not be null");
        if (!Double.isFinite(weight)) {
            throw new IllegalArgumentException("Edge weight must be finite, got: " + weight);
        }
    }
}

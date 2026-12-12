package com.msp.graph.mst;

import java.util.List;
import java.util.Objects;

/**
 * Immutable Minimum Spanning Tree (or Minimum Spanning Forest when disconnected) result.
 *
 * @param edges       selected edges in the MST/MSF
 * @param totalWeight sum of weights of all selected edges
 * @param isConnected {@code true} if the graph is connected and forms a single spanning tree
 * @param <T>         node identifier type
 */
public record MstResult<T>(List<MstEdge<T>> edges, double totalWeight, boolean isConnected) {

    public MstResult {
        Objects.requireNonNull(edges, "MST edges must not be null");
        if (!Double.isFinite(totalWeight)) {
            throw new IllegalArgumentException("Total weight must be finite, got: " + totalWeight);
        }
        edges = List.copyOf(edges);
    }
}

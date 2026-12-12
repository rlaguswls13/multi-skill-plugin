package com.msp.graph.spof;

import java.util.Objects;
import java.util.Set;

/**
 * Immutable Single-Point-of-Failure (SPOF) analysis result for an undirected graph.
 *
 * @param articulationPoints  cut vertices whose removal increases the number of connected components
 * @param bridges             cut edges whose removal increases the number of connected components
 * @param connectedComponents total number of connected components in the graph
 * @param <T>                 node identifier type
 */
public record SpofAnalysisResult<T>(
        Set<T> articulationPoints,
        Set<UndirectedEdge<T>> bridges,
        int connectedComponents) {

    public SpofAnalysisResult {
        Objects.requireNonNull(articulationPoints, "Articulation points must not be null");
        Objects.requireNonNull(bridges, "Bridges must not be null");
        if (connectedComponents < 0) {
            throw new IllegalArgumentException(
                    "Connected components must be non-negative, got: " + connectedComponents);
        }
        articulationPoints = Set.copyOf(articulationPoints);
        bridges = Set.copyOf(bridges);
    }

    /**
     * Returns {@code true} if the graph contains at least one articulation point or bridge.
     */
    public boolean hasSinglePointsOfFailure() {
        return !articulationPoints.isEmpty() || !bridges.isEmpty();
    }
}

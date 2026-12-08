package com.msp.graph.dijkstra;

import java.util.List;
import java.util.Objects;

/**
 * Immutable shortest-path result containing the ordered sequence of nodes from start to target
 * and the cumulative traversal cost.
 *
 * @param nodes     ordered path from start node to target node (immutable)
 * @param totalCost sum of edge weights along the path
 * @param <T>       node identifier type
 */
public record PathResult<T>(List<T> nodes, double totalCost) {

    public PathResult {
        Objects.requireNonNull(nodes, "Path nodes must not be null");
        if (!Double.isFinite(totalCost) || totalCost < 0.0) {
            throw new IllegalArgumentException(
                    "Total cost must be finite and non-negative, got: " + totalCost);
        }
        nodes = List.copyOf(nodes);
    }

    /**
     * Returns the number of edges traversed in this path.
     */
    public int hopCount() {
        return Math.max(0, nodes.size() - 1);
    }
}

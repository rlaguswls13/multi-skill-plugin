package com.msp.graph.astar;

import java.util.List;
import java.util.Objects;

/**
 * Immutable result of an A* shortest-path search.
 *
 * @param path          ordered sequence of nodes from start to goal (inclusive)
 * @param totalCost     cumulative edge weight along {@code path}
 * @param expandedNodes number of distinct settled nodes expanded during the search
 * @param <T>           node identifier type
 */
public record AStarResult<T>(List<T> path, double totalCost, int expandedNodes) {

    public AStarResult {
        Objects.requireNonNull(path, "Path must not be null");
        if (!Double.isFinite(totalCost) || totalCost < 0.0) {
            throw new IllegalArgumentException(
                    "Total cost must be finite and non-negative, got: " + totalCost);
        }
        if (expandedNodes < 0) {
            throw new IllegalArgumentException(
                    "Expanded node count must be non-negative, got: " + expandedNodes);
        }
        path = List.copyOf(path);
    }

    /**
     * Returns the number of edges traversed in this path.
     */
    public int hopCount() {
        return Math.max(0, path.size() - 1);
    }
}

package com.msp.graph.mcmf;

import java.util.List;
import java.util.Objects;

/**
 * Result of a Minimum-Cost Maximum-Flow (MCMF) computation.
 *
 * @param totalFlow         total units of flow sent from source to sink
 * @param totalCost         minimum total cost achieved for {@code totalFlow}
 * @param edgeAllocations   per-edge flow allocations in insertion order
 * @param targetFlowReached {@code true} if unbounded or if the requested {@code maxFlowLimit} was fully satisfied
 * @param <T>               vertex identifier type
 */
public record McmfResult<T>(
        long totalFlow,
        long totalCost,
        List<McmfEdge<T>> edgeAllocations,
        boolean targetFlowReached
) {
    public McmfResult {
        Objects.requireNonNull(edgeAllocations, "edgeAllocations must not be null");
        edgeAllocations = List.copyOf(edgeAllocations);
    }
}

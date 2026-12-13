package com.msp.graph.mcmf;

import java.util.Objects;

/**
 * Immutable directed edge allocation in a Minimum-Cost Maximum-Flow network.
 *
 * @param from     source vertex
 * @param to       target vertex
 * @param capacity non-negative edge capacity
 * @param unitCost cost per unit of flow (may be positive, zero, or negative)
 * @param flow     allocated flow ({@code 0 <= flow <= capacity})
 * @param <T>      vertex identifier type
 */
public record McmfEdge<T>(T from, T to, long capacity, long unitCost, long flow) {

    public McmfEdge {
        Objects.requireNonNull(from, "from must not be null");
        Objects.requireNonNull(to, "to must not be null");
        if (capacity < 0L) {
            throw new IllegalArgumentException("capacity must be >= 0: " + capacity);
        }
        if (flow < 0L || flow > capacity) {
            throw new IllegalArgumentException("flow must be in [0, capacity]: " + flow);
        }
    }

    /**
     * Returns the total cost incurred on this edge ({@code flow * unitCost}).
     */
    public long totalCost() {
        return Math.multiplyExact(flow, unitCost);
    }
}

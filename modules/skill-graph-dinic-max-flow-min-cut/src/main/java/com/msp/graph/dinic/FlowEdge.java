package com.msp.graph.dinic;

import java.util.Objects;

/**
 * Immutable directed flow edge capturing capacity and assigned flow.
 *
 * @param from     source vertex
 * @param to       target vertex
 * @param capacity non-negative edge capacity
 * @param flow     assigned flow along this edge ({@code 0 <= flow <= capacity})
 * @param <T>      vertex identifier type
 */
public record FlowEdge<T>(T from, T to, double capacity, double flow) {

    public FlowEdge {
        Objects.requireNonNull(from, "from must not be null");
        Objects.requireNonNull(to, "to must not be null");
        if (!Double.isFinite(capacity) || capacity < 0.0) {
            throw new IllegalArgumentException("capacity must be finite and >= 0: " + capacity);
        }
        if (!Double.isFinite(flow) || flow < -1e-9) {
            throw new IllegalArgumentException("flow must be finite and >= 0: " + flow);
        }
    }

    /**
     * Returns the unused residual capacity on this forward edge.
     */
    public double remainingCapacity() {
        double remaining = capacity - flow;
        return remaining < 1e-12 ? 0.0 : remaining;
    }
}

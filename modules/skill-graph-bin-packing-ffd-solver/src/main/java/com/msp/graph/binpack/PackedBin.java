package com.msp.graph.binpack;

import java.util.List;
import java.util.Objects;

/**
 * Immutable snapshot of a single packed bin/container.
 *
 * @param binIndex     0-based bin index
 * @param capacity     maximum capacity of the bin
 * @param items        immutable list of items assigned to this bin
 * @param usedCapacity total capacity consumed by assigned items
 * @param <T>          payload type
 */
public record PackedBin<T>(int binIndex, double capacity, List<PackItem<T>> items, double usedCapacity) {

    public PackedBin {
        if (binIndex < 0) {
            throw new IllegalArgumentException("binIndex must be non-negative, got: " + binIndex);
        }
        if (!Double.isFinite(capacity) || capacity <= 0.0) {
            throw new IllegalArgumentException("capacity must be finite and positive, got: " + capacity);
        }
        Objects.requireNonNull(items, "items must not be null");
        if (!Double.isFinite(usedCapacity) || usedCapacity < 0.0) {
            throw new IllegalArgumentException("usedCapacity must be finite and non-negative, got: " + usedCapacity);
        }
        items = List.copyOf(items);
    }

    /**
     * Returns remaining unused capacity in this bin (clamped to {@code >= 0.0}).
     */
    public double remainingCapacity() {
        return Math.max(0.0, capacity - usedCapacity);
    }

    /**
     * Returns bin utilization ratio in {@code [0.0, 1.0]}.
     */
    public double utilizationRatio() {
        return Math.min(1.0, usedCapacity / capacity);
    }
}

package com.msp.graph.binpack;

import java.util.Objects;

/**
 * Immutable item to be allocated into a fixed-capacity bin.
 *
 * @param item domain payload or identifier (non-null)
 * @param size positive finite resource demand (e.g., CPU cores, memory GiB, weight)
 * @param <T>  payload type
 */
public record PackItem<T>(T item, double size) {

    public PackItem {
        Objects.requireNonNull(item, "Item payload must not be null");
        if (!Double.isFinite(size) || size <= 0.0) {
            throw new IllegalArgumentException("Item size must be finite and positive, got: " + size);
        }
    }
}

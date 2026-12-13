package com.msp.prob.lossycounting;

import java.util.Objects;

/**
 * Immutable entry returned by {@link LossyCounting}.
 *
 * <p>In Manku-Motwani Lossy Counting, an item's true frequency {@code f} satisfies:
 * {@code estimatedCount <= f <= estimatedCount + maxError}.
 *
 * @param item           the tracked element
 * @param estimatedCount observed frequency since insertion
 * @param maxError       maximum possible underestimation error ({@code delta = b_insert - 1})
 * @param <T>            item type
 */
public record LossyEntry<T>(T item, long estimatedCount, long maxError) {

    public LossyEntry {
        Objects.requireNonNull(item, "item must not be null");
        if (estimatedCount < 0) {
            throw new IllegalArgumentException("estimatedCount must be >= 0: " + estimatedCount);
        }
        if (maxError < 0) {
            throw new IllegalArgumentException("maxError must be >= 0: " + maxError);
        }
    }

    /**
     * Returns the upper bound on the item's true frequency: {@code estimatedCount + maxError}.
     */
    public long upperBoundCount() {
        return Math.addExact(estimatedCount, maxError);
    }
}

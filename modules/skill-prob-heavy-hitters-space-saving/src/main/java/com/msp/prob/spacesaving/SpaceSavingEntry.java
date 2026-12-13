package com.msp.prob.spacesaving;

import java.util.Objects;

/**
 * Immutable entry returned by {@link SpaceSavingSummary}, representing a tracked item's
 * upper-bound frequency estimate and maximum overestimation error.
 *
 * <p>For any tracked item, its true frequency {@code f} satisfies:
 * {@code estimatedCount - maxError <= f <= estimatedCount}.
 *
 * @param item           the tracked element
 * @param estimatedCount upper-bound frequency estimate
 * @param maxError       maximum possible overestimation error
 * @param <T>            item type
 */
public record SpaceSavingEntry<T>(T item, long estimatedCount, long maxError) {

    public SpaceSavingEntry {
        Objects.requireNonNull(item, "item must not be null");
        if (estimatedCount < 0) {
            throw new IllegalArgumentException("estimatedCount must be >= 0: " + estimatedCount);
        }
        if (maxError < 0) {
            throw new IllegalArgumentException("maxError must be >= 0: " + maxError);
        }
        if (maxError > estimatedCount) {
            throw new IllegalArgumentException(
                    "maxError (" + maxError + ") must not exceed estimatedCount (" + estimatedCount + ")");
        }
    }

    /**
     * Returns the guaranteed lower bound on the item's true frequency:
     * {@code estimatedCount - maxError}.
     */
    public long guaranteedMinCount() {
        return estimatedCount - maxError;
    }
}

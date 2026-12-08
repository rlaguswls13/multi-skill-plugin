package com.msp.prob.misragries;

import java.util.Objects;

/**
 * Immutable heavy-hitter entry returned by {@link MisraGriesSummary}.
 *
 * @param item           the tracked stream element
 * @param estimatedCount the Misra-Gries lower-bound frequency estimate
 * @param <T>            element type
 */
public record HeavyHitter<T>(T item, long estimatedCount) {

    public HeavyHitter {
        Objects.requireNonNull(item, "item must not be null");
        if (estimatedCount < 0) {
            throw new IllegalArgumentException("estimatedCount must be >= 0, got: " + estimatedCount);
        }
    }
}

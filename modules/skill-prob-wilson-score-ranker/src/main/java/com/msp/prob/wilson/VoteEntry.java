package com.msp.prob.wilson;

import java.util.Objects;

/**
 * Input item with positive and negative vote counts for Wilson ranking.
 *
 * @param item      non-null item identifier or payload
 * @param positives non-negative positive vote count
 * @param negatives non-negative negative vote count
 * @param <T>       item type
 */
public record VoteEntry<T>(T item, long positives, long negatives) {

    public VoteEntry {
        Objects.requireNonNull(item, "item must not be null");
        if (positives < 0L) {
            throw new IllegalArgumentException("positives must be >= 0, got: " + positives);
        }
        if (negatives < 0L) {
            throw new IllegalArgumentException("negatives must be >= 0, got: " + negatives);
        }
    }
}

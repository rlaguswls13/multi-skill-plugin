package com.msp.time.intervaltree;

import java.util.Objects;

/**
 * Represents a pair of overlapping {@link TimeInterval} entries.
 */
public record IntervalOverlapPair<T>(TimeInterval<T> first, TimeInterval<T> second) {

    public IntervalOverlapPair {
        Objects.requireNonNull(first, "first must not be null");
        Objects.requireNonNull(second, "second must not be null");
    }

    public long overlapStart() {
        return Math.max(first.start(), second.start());
    }

    public long overlapEnd() {
        return Math.min(first.end(), second.end());
    }

    public long overlapLength() {
        return Math.max(0L, overlapEnd() - overlapStart());
    }
}

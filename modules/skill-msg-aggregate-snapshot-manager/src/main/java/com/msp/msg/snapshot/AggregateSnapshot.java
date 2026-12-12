package com.msp.msg.snapshot;

import java.time.Instant;
import java.util.Objects;

/**
 * Immutable snapshot of an event-sourced aggregate's state at a specific version.
 *
 * @param <T> aggregate state type
 */
public record AggregateSnapshot<T>(
        String aggregateId,
        long version,
        T state,
        Instant createdAt
) {
    public AggregateSnapshot {
        if (aggregateId == null || aggregateId.isBlank()) {
            throw new IllegalArgumentException("aggregateId must not be blank");
        }
        if (version < 1L) {
            throw new IllegalArgumentException("version must be >= 1");
        }
        Objects.requireNonNull(state, "state must not be null");
        Objects.requireNonNull(createdAt, "createdAt must not be null");
    }
}

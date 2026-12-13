package com.msp.msg.splitter;

import java.util.Objects;
import java.util.Optional;

/**
 * Result of offering a {@link MessageChunk} to a {@link MessageAggregator}.
 *
 * @param <T> item type
 */
public record ChunkAcceptResult<T>(
        Status status,
        Optional<AggregatedMessage<T>> aggregatedMessage
) {
    public enum Status {
        ACCEPTED,
        DUPLICATE_IGNORED,
        COMPLETED,
        ALREADY_COMPLETED
    }

    public ChunkAcceptResult {
        Objects.requireNonNull(status, "status must not be null");
        Objects.requireNonNull(aggregatedMessage, "aggregatedMessage must not be null");
    }
}

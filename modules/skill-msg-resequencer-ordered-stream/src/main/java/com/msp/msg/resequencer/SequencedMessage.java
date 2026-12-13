package com.msp.msg.resequencer;

import java.time.Instant;
import java.util.Objects;

/**
 * Immutable sequenced message belonging to a logical stream.
 *
 * @param <T> payload type
 */
public record SequencedMessage<T>(
        String streamKey,
        long sequenceNumber,
        T payload,
        Instant receivedAt
) {
    public SequencedMessage {
        if (streamKey == null || streamKey.isBlank()) {
            throw new IllegalArgumentException("streamKey must not be blank");
        }
        if (sequenceNumber < 0) {
            throw new IllegalArgumentException("sequenceNumber must be >= 0, got: " + sequenceNumber);
        }
        Objects.requireNonNull(receivedAt, "receivedAt must not be null");
    }
}

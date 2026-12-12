package com.msp.msg.eventstore;

import java.time.Instant;
import java.util.Map;
import java.util.Objects;

/**
 * Immutable persisted event record assigned both a global sequence number and a per-stream version.
 */
public record StoredEvent(
        long globalSequence,
        String streamId,
        long streamVersion,
        String eventType,
        String payload,
        Map<String, String> metadata,
        Instant timestamp
) {
    public StoredEvent {
        if (globalSequence < 1) {
            throw new IllegalArgumentException("globalSequence must be >= 1");
        }
        if (streamId == null || streamId.isBlank()) {
            throw new IllegalArgumentException("streamId must not be blank");
        }
        if (streamVersion < 1) {
            throw new IllegalArgumentException("streamVersion must be >= 1");
        }
        if (eventType == null || eventType.isBlank()) {
            throw new IllegalArgumentException("eventType must not be blank");
        }
        Objects.requireNonNull(payload, "payload must not be null");
        metadata = metadata == null ? Map.of() : Map.copyOf(metadata);
        Objects.requireNonNull(timestamp, "timestamp must not be null");
    }
}

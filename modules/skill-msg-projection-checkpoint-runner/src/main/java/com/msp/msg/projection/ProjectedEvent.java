package com.msp.msg.projection;

import java.util.Objects;

/**
 * Event envelope fed into a projection handler with a strictly increasing global sequence number.
 */
public record ProjectedEvent(
        long globalSequence,
        String streamId,
        String eventType,
        String payload
) {
    public ProjectedEvent {
        if (globalSequence < 1L) {
            throw new IllegalArgumentException("globalSequence must be >= 1");
        }
        if (streamId == null || streamId.isBlank()) {
            throw new IllegalArgumentException("streamId must not be blank");
        }
        if (eventType == null || eventType.isBlank()) {
            throw new IllegalArgumentException("eventType must not be blank");
        }
        Objects.requireNonNull(payload, "payload must not be null");
    }
}

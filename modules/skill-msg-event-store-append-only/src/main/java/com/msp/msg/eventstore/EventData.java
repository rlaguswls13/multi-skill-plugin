package com.msp.msg.eventstore;

import java.util.Map;
import java.util.Objects;

/**
 * Uncommitted domain event payload to be appended to an event stream.
 */
public record EventData(
        String eventType,
        String payload,
        Map<String, String> metadata
) {
    public EventData {
        if (eventType == null || eventType.isBlank()) {
            throw new IllegalArgumentException("eventType must not be blank");
        }
        Objects.requireNonNull(payload, "payload must not be null");
        metadata = metadata == null ? Map.of() : Map.copyOf(metadata);
    }

    public static EventData of(String eventType, String payload) {
        return new EventData(eventType, payload, Map.of());
    }

    public static EventData of(String eventType, String payload, Map<String, String> metadata) {
        return new EventData(eventType, payload, metadata);
    }
}

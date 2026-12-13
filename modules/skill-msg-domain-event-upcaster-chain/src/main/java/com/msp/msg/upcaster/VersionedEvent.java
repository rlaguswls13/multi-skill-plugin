package com.msp.msg.upcaster;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Immutable representation of a schema-versioned domain event.
 */
public record VersionedEvent(
        String eventType,
        int schemaVersion,
        String payload,
        Map<String, String> metadata
) {
    public VersionedEvent {
        if (eventType == null || eventType.isBlank()) {
            throw new IllegalArgumentException("eventType must not be blank");
        }
        if (schemaVersion < 1) {
            throw new IllegalArgumentException("schemaVersion must be >= 1, got: " + schemaVersion);
        }
        Objects.requireNonNull(payload, "payload must not be null");
        Map<String, String> copy = new LinkedHashMap<>();
        if (metadata != null) {
            for (Map.Entry<String, String> entry : metadata.entrySet()) {
                if (entry.getKey() == null || entry.getKey().isBlank()) {
                    throw new IllegalArgumentException("metadata key must not be blank");
                }
                copy.put(entry.getKey(), Objects.requireNonNull(entry.getValue(), "metadata value must not be null"));
            }
        }
        metadata = Collections.unmodifiableMap(copy);
    }

    public static VersionedEvent of(String eventType, int schemaVersion, String payload) {
        return new VersionedEvent(eventType, schemaVersion, payload, Map.of());
    }

    public static VersionedEvent of(String eventType, int schemaVersion, String payload, Map<String, String> metadata) {
        return new VersionedEvent(eventType, schemaVersion, payload, metadata);
    }

    public VersionedEvent withVersion(int newVersion, String newPayload) {
        return new VersionedEvent(this.eventType, newVersion, newPayload, this.metadata);
    }

    public VersionedEvent withTypeAndVersion(String newEventType, int newVersion, String newPayload) {
        return new VersionedEvent(newEventType, newVersion, newPayload, this.metadata);
    }

    public VersionedEvent withMetadata(String key, String value) {
        Map<String, String> updated = new LinkedHashMap<>(this.metadata);
        updated.put(key, value);
        return new VersionedEvent(this.eventType, this.schemaVersion, this.payload, updated);
    }
}

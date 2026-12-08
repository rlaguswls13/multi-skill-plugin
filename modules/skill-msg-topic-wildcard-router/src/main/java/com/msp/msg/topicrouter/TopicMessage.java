package com.msp.msg.topicrouter;

import java.util.Objects;

/**
 * Immutable message envelope delivered to matched topic subscribers.
 */
public record TopicMessage<T>(String topic, T payload) {
    public TopicMessage {
        if (topic == null || topic.isBlank()) {
            throw new IllegalArgumentException("topic must not be null or blank");
        }
        Objects.requireNonNull(payload, "payload must not be null");
    }
}

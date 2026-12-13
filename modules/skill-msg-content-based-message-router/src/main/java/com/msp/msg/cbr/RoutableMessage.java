package com.msp.msg.cbr;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Immutable message carrying headers and structured payload fields for content-based routing.
 */
public record RoutableMessage(
        String messageId,
        Map<String, String> headers,
        Map<String, Object> payload
) {
    public RoutableMessage {
        if (messageId == null || messageId.isBlank()) {
            throw new IllegalArgumentException("messageId must not be blank");
        }
        Map<String, String> headerCopy = new LinkedHashMap<>();
        if (headers != null) {
            headerCopy.putAll(headers);
        }
        headers = Collections.unmodifiableMap(headerCopy);

        Map<String, Object> payloadCopy = new LinkedHashMap<>();
        if (payload != null) {
            payloadCopy.putAll(payload);
        }
        payload = Collections.unmodifiableMap(payloadCopy);
    }

    public static Builder builder(String messageId) {
        return new Builder(messageId);
    }

    public String header(String key) {
        return headers.get(key);
    }

    public Object payloadField(String key) {
        return payload.get(key);
    }

    public String payloadString(String key) {
        Object val = payload.get(key);
        return val == null ? null : val.toString();
    }

    public static final class Builder {
        private final String messageId;
        private final Map<String, String> headers = new LinkedHashMap<>();
        private final Map<String, Object> payload = new LinkedHashMap<>();

        private Builder(String messageId) {
            this.messageId = messageId;
        }

        public Builder header(String key, String value) {
            if (key == null || key.isBlank()) {
                throw new IllegalArgumentException("header key must not be blank");
            }
            this.headers.put(key, Objects.requireNonNull(value, "header value must not be null"));
            return this;
        }

        public Builder headers(Map<String, String> headers) {
            Objects.requireNonNull(headers, "headers must not be null");
            headers.forEach(this::header);
            return this;
        }

        public Builder field(String key, Object value) {
            if (key == null || key.isBlank()) {
                throw new IllegalArgumentException("payload field key must not be blank");
            }
            this.payload.put(key, value);
            return this;
        }

        public Builder payload(Map<String, Object> payload) {
            Objects.requireNonNull(payload, "payload must not be null");
            payload.forEach(this::field);
            return this;
        }

        public RoutableMessage build() {
            return new RoutableMessage(messageId, headers, payload);
        }
    }
}

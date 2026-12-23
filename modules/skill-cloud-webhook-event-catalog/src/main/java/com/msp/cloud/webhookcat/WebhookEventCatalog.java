package com.msp.cloud.webhookcat;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Registry for subscribable webhook event schemas, wildcard topic matching,
 * required payload field validation, and delivery retry policies.
 */
public final class WebhookEventCatalog {

    public record DeliveryPolicy(Duration timeout, int maxRetries) {
        public DeliveryPolicy {
            Objects.requireNonNull(timeout, "timeout must not be null");
            if (timeout.isZero() || timeout.isNegative() || maxRetries < 0) {
                throw new IllegalArgumentException("timeout must be > 0 and maxRetries >= 0");
            }
        }
    }

    public record EventSchema(
            String eventType,
            String version,
            Set<String> requiredFields,
            DeliveryPolicy deliveryPolicy) {
        public EventSchema {
            Objects.requireNonNull(eventType, "eventType must not be null");
            Objects.requireNonNull(version, "version must not be null");
            requiredFields = Set.copyOf(Objects.requireNonNull(requiredFields, "requiredFields must not be null"));
            Objects.requireNonNull(deliveryPolicy, "deliveryPolicy must not be null");
        }
    }

    private final Map<String, EventSchema> schemas = new LinkedHashMap<>();

    public synchronized WebhookEventCatalog register(EventSchema schema) {
        Objects.requireNonNull(schema, "schema must not be null");
        schemas.put(schema.eventType(), schema);
        return this;
    }

    public synchronized List<EventSchema> matchSubscriptionPattern(String pattern) {
        Objects.requireNonNull(pattern, "pattern must not be null");
        return schemas.values().stream()
                .filter(s -> matchesWildcard(pattern, s.eventType()))
                .toList();
    }

    public synchronized List<String> validatePayload(String eventType, Map<String, ?> payload) {
        EventSchema schema = schemas.get(eventType);
        if (schema == null) {
            return List.of("Unknown event type: " + eventType);
        }
        Objects.requireNonNull(payload, "payload must not be null");
        return schema.requiredFields().stream()
                .filter(f -> !payload.containsKey(f) || payload.get(f) == null)
                .map(f -> "Missing required field: " + f)
                .sorted()
                .toList();
    }

    public static boolean matchesWildcard(String pattern, String eventType) {
        if ("*".equals(pattern)) return true;
        if (pattern.endsWith(".*")) {
            String prefix = pattern.substring(0, pattern.length() - 1);
            return eventType.startsWith(prefix);
        }
        return pattern.equals(eventType);
    }
}

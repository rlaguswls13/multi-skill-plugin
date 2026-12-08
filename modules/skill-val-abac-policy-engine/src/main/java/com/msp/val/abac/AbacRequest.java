package com.msp.val.abac;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Immutable ABAC evaluation request encapsulating subject, resource, action, and environment attributes.
 */
public record AbacRequest(
        Map<String, Object> subject,
        Map<String, Object> resource,
        Map<String, Object> action,
        Map<String, Object> environment
) {
    public AbacRequest {
        subject = copyMap(subject);
        resource = copyMap(resource);
        action = copyMap(action);
        environment = copyMap(environment);
    }

    public static Builder builder() {
        return new Builder();
    }

    public Object subject(String key) {
        return subject.get(key);
    }

    public Object resource(String key) {
        return resource.get(key);
    }

    public Object action(String key) {
        return action.get(key);
    }

    public Object environment(String key) {
        return environment.get(key);
    }

    private static Map<String, Object> copyMap(Map<String, Object> input) {
        if (input == null || input.isEmpty()) {
            return Map.of();
        }
        Map<String, Object> copy = new LinkedHashMap<>();
        for (Map.Entry<String, Object> entry : input.entrySet()) {
            if (entry.getKey() == null || entry.getKey().isBlank()) {
                throw new IllegalArgumentException("Attribute key must not be null or blank");
            }
            copy.put(entry.getKey(), entry.getValue());
        }
        return Collections.unmodifiableMap(copy);
    }

    public static final class Builder {
        private final Map<String, Object> subject = new LinkedHashMap<>();
        private final Map<String, Object> resource = new LinkedHashMap<>();
        private final Map<String, Object> action = new LinkedHashMap<>();
        private final Map<String, Object> environment = new LinkedHashMap<>();

        public Builder subject(String key, Object value) {
            subject.put(key, value);
            return this;
        }

        public Builder resource(String key, Object value) {
            resource.put(key, value);
            return this;
        }

        public Builder action(String key, Object value) {
            action.put(key, value);
            return this;
        }

        public Builder environment(String key, Object value) {
            environment.put(key, value);
            return this;
        }

        public AbacRequest build() {
            return new AbacRequest(subject, resource, action, environment);
        }
    }
}

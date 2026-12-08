package com.msp.msg.dagworkflow;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Thread-safe shared execution context passed across DAG workflow tasks.
 */
public final class WorkflowContext {

    private final ConcurrentHashMap<String, Object> data = new ConcurrentHashMap<>();

    public void put(String key, Object value) {
        if (key == null || key.isBlank()) {
            throw new IllegalArgumentException("Context key must not be null or blank");
        }
        Objects.requireNonNull(value, "Context value must not be null");
        data.put(key, value);
    }

    public Object get(String key) {
        return data.get(key);
    }

    public <T> T get(String key, Class<T> type) {
        Objects.requireNonNull(type, "type must not be null");
        Object val = data.get(key);
        if (val == null) {
            return null;
        }
        return type.cast(val);
    }

    public boolean containsKey(String key) {
        return data.containsKey(key);
    }

    public Map<String, Object> snapshot() {
        return Collections.unmodifiableMap(new LinkedHashMap<>(data));
    }
}

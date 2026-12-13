package com.msp.obs.mdcbridge;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Immutable snapshot of MDC key-value pairs with deterministic insertion order.
 */
public final class MdcContext {

    private static final MdcContext EMPTY = new MdcContext(Collections.emptyMap());

    private final Map<String, String> entries;

    private MdcContext(Map<String, String> entries) {
        this.entries = entries;
    }

    public static MdcContext empty() {
        return EMPTY;
    }

    public static MdcContext of(String key, String value) {
        validateKey(key);
        Objects.requireNonNull(value, "value must not be null");
        Map<String, String> map = new LinkedHashMap<>(2);
        map.put(key, value);
        return new MdcContext(Collections.unmodifiableMap(map));
    }

    public static MdcContext of(Map<String, String> entries) {
        Objects.requireNonNull(entries, "entries must not be null");
        if (entries.isEmpty()) {
            return EMPTY;
        }
        Map<String, String> copy = new LinkedHashMap<>(entries.size());
        for (Map.Entry<String, String> entry : entries.entrySet()) {
            validateKey(entry.getKey());
            Objects.requireNonNull(entry.getValue(), "value for key '" + entry.getKey() + "' must not be null");
            copy.put(entry.getKey(), entry.getValue());
        }
        return new MdcContext(Collections.unmodifiableMap(copy));
    }

    public MdcContext with(String key, String value) {
        validateKey(key);
        Objects.requireNonNull(value, "value must not be null");
        Map<String, String> copy = new LinkedHashMap<>(this.entries);
        copy.put(key, value);
        return new MdcContext(Collections.unmodifiableMap(copy));
    }

    public MdcContext withAll(Map<String, String> additional) {
        Objects.requireNonNull(additional, "additional must not be null");
        if (additional.isEmpty()) {
            return this;
        }
        Map<String, String> copy = new LinkedHashMap<>(this.entries);
        for (Map.Entry<String, String> entry : additional.entrySet()) {
            validateKey(entry.getKey());
            Objects.requireNonNull(entry.getValue(), "value for key '" + entry.getKey() + "' must not be null");
            copy.put(entry.getKey(), entry.getValue());
        }
        return new MdcContext(Collections.unmodifiableMap(copy));
    }

    public MdcContext without(String key) {
        validateKey(key);
        if (!this.entries.containsKey(key)) {
            return this;
        }
        if (this.entries.size() == 1) {
            return EMPTY;
        }
        Map<String, String> copy = new LinkedHashMap<>(this.entries);
        copy.remove(key);
        return new MdcContext(Collections.unmodifiableMap(copy));
    }

    public String get(String key) {
        return entries.get(key);
    }

    public String getOrDefault(String key, String defaultValue) {
        return entries.getOrDefault(key, defaultValue);
    }

    public boolean containsKey(String key) {
        return entries.containsKey(key);
    }

    public boolean isEmpty() {
        return entries.isEmpty();
    }

    public int size() {
        return entries.size();
    }

    public Map<String, String> asMap() {
        return entries;
    }

    private static void validateKey(String key) {
        if (key == null || key.isBlank()) {
            throw new IllegalArgumentException("MDC key must not be null or blank");
        }
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof MdcContext that)) {
            return false;
        }
        return entries.equals(that.entries);
    }

    @Override
    public int hashCode() {
        return entries.hashCode();
    }

    @Override
    public String toString() {
        return "MdcContext" + entries;
    }
}

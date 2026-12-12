package com.msp.val.ruleengine;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Mutable working memory of facts evaluated and mutated by forward-chaining business rules.
 * Tracks state mutations to detect convergence across inference passes.
 */
public final class FactContext {

    private final Map<String, Object> facts;
    private boolean dirty;

    public FactContext(Map<String, Object> initialFacts) {
        if (initialFacts == null) {
            throw new IllegalArgumentException("initialFacts must not be null");
        }
        this.facts = new LinkedHashMap<>(initialFacts);
        this.dirty = false;
    }

    public Object get(String key) {
        return facts.get(key);
    }

    public <T> T getAs(String key, Class<T> type) {
        Object value = facts.get(key);
        if (value == null) {
            return null;
        }
        if (!type.isInstance(value)) {
            throw new ClassCastException("Fact '" + key + "' is of type " + value.getClass().getName()
                    + ", expected " + type.getName());
        }
        return type.cast(value);
    }

    public double getDouble(String key, double defaultValue) {
        Object value = facts.get(key);
        if (value instanceof Number n) {
            return n.doubleValue();
        }
        return defaultValue;
    }

    public boolean getBoolean(String key, boolean defaultValue) {
        Object value = facts.get(key);
        if (value instanceof Boolean b) {
            return b;
        }
        return defaultValue;
    }

    public boolean contains(String key) {
        return facts.containsKey(key);
    }

    public FactContext set(String key, Object value) {
        if (key == null || key.isBlank()) {
            throw new IllegalArgumentException("Fact key must not be null or blank");
        }
        boolean existed = facts.containsKey(key);
        Object previous = facts.put(key, value);
        if (!existed || !Objects.equals(previous, value)) {
            this.dirty = true;
        }
        return this;
    }

    public Object remove(String key) {
        if (facts.containsKey(key)) {
            this.dirty = true;
            return facts.remove(key);
        }
        return null;
    }

    public Map<String, Object> snapshot() {
        return Collections.unmodifiableMap(new LinkedHashMap<>(facts));
    }

    boolean consumeDirty() {
        boolean wasDirty = this.dirty;
        this.dirty = false;
        return wasDirty;
    }
}

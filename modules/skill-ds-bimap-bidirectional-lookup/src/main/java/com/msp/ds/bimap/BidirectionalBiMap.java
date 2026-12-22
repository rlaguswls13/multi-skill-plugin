package com.msp.ds.bimap;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Strict 1:1 bidirectional O(1) map supporting both {@code key -> value} and {@code value -> key}
 * lookups with uniqueness enforcement and {@link #forcePut} overwrite semantics.
 */
public final class BidirectionalBiMap<K, V> {

    private final Map<K, V> forward = new HashMap<>();
    private final Map<V, K> backward = new HashMap<>();

    public V put(K key, V value) {
        Objects.requireNonNull(key, "key cannot be null");
        Objects.requireNonNull(value, "value cannot be null");
        K existingKeyForValue = backward.get(value);
        if (existingKeyForValue != null && !existingKeyForValue.equals(key)) {
            throw new IllegalArgumentException("Value already mapped to key: " + existingKeyForValue);
        }
        V prevValue = forward.put(key, value);
        if (prevValue != null) {
            backward.remove(prevValue);
        }
        backward.put(value, key);
        return prevValue;
    }

    public V forcePut(K key, V value) {
        Objects.requireNonNull(key, "key cannot be null");
        Objects.requireNonNull(value, "value cannot be null");
        K oldKey = backward.remove(value);
        if (oldKey != null) {
            forward.remove(oldKey);
        }
        V oldVal = forward.put(key, value);
        if (oldVal != null) {
            backward.remove(oldVal);
        }
        backward.put(value, key);
        return oldVal;
    }

    public V get(K key) {
        return forward.get(key);
    }

    public K getKey(V value) {
        return backward.get(value);
    }

    public V removeByKey(K key) {
        V val = forward.remove(key);
        if (val != null) {
            backward.remove(val);
        }
        return val;
    }

    public K removeByValue(V value) {
        K key = backward.remove(value);
        if (key != null) {
            forward.remove(key);
        }
        return key;
    }

    public int size() {
        return forward.size();
    }

    public Map<V, K> inverseView() {
        return Collections.unmodifiableMap(backward);
    }
}

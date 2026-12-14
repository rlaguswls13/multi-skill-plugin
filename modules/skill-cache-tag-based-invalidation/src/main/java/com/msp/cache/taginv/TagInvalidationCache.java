package com.msp.cache.taginv;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Tag-indexed cache supporting O(k) cascading invalidation by single or multiple tags (Pure Java 21).
 */
public final class TagInvalidationCache<K, V> {

    private final Map<K, V> values = new LinkedHashMap<>();
    private final Map<K, Set<String>> keyToTags = new LinkedHashMap<>();
    private final Map<String, Set<K>> tagToKeys = new LinkedHashMap<>();

    public synchronized void put(K key, V value, String... tags) {
        put(key, value, Set.of(tags));
    }

    public synchronized void put(K key, V value, Set<String> tags) {
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(value, "value");
        Objects.requireNonNull(tags, "tags");
        remove(key);
        values.put(key, value);
        Set<String> copied = new LinkedHashSet<>(tags);
        keyToTags.put(key, copied);
        for (String tag : copied) {
            tagToKeys.computeIfAbsent(tag, t -> new LinkedHashSet<>()).add(key);
        }
    }

    public synchronized Optional<V> get(K key) {
        return Optional.ofNullable(values.get(Objects.requireNonNull(key, "key")));
    }

    public synchronized boolean remove(K key) {
        Objects.requireNonNull(key, "key");
        if (!values.containsKey(key)) return false;
        values.remove(key);
        Set<String> oldTags = keyToTags.remove(key);
        if (oldTags != null) {
            for (String tag : oldTags) {
                Set<K> keys = tagToKeys.get(tag);
                if (keys != null) {
                    keys.remove(key);
                    if (keys.isEmpty()) tagToKeys.remove(tag);
                }
            }
        }
        return true;
    }

    public synchronized int invalidateTag(String tag) {
        Objects.requireNonNull(tag, "tag");
        Set<K> keys = tagToKeys.get(tag);
        if (keys == null || keys.isEmpty()) return 0;
        Set<K> snapshot = new LinkedHashSet<>(keys);
        int count = 0;
        for (K k : snapshot) {
            if (remove(k)) count++;
        }
        return count;
    }

    public synchronized int invalidateAnyTags(String... tags) {
        int total = 0;
        for (String t : tags) total += invalidateTag(t);
        return total;
    }

    public synchronized int size() {
        return values.size();
    }

    public synchronized Set<String> tagsFor(K key) {
        Set<String> t = keyToTags.get(key);
        return t == null ? Set.of() : Set.copyOf(t);
    }
}

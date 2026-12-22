package com.msp.ds.multimap;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Lightweight MultiMap supporting both ordered {@link Mode#LIST} (duplicates allowed) and
 * deduplicated {@link Mode#SET} per-key value collections.
 */
public final class IndexedMultiMap<K, V> {

    public enum Mode { LIST, SET }

    private final Mode mode;
    private final Map<K, Collection<V>> storage = new LinkedHashMap<>();
    private int totalValues = 0;

    public IndexedMultiMap(Mode mode) {
        this.mode = Objects.requireNonNull(mode, "mode cannot be null");
    }

    public static <K, V> IndexedMultiMap<K, V> listMultiMap() {
        return new IndexedMultiMap<>(Mode.LIST);
    }

    public static <K, V> IndexedMultiMap<K, V> setMultiMap() {
        return new IndexedMultiMap<>(Mode.SET);
    }

    public boolean put(K key, V value) {
        Objects.requireNonNull(key, "key cannot be null");
        Collection<V> bucket = storage.computeIfAbsent(key,
                ignored -> mode == Mode.LIST ? new ArrayList<>() : new LinkedHashSet<>());
        if (bucket.add(value)) {
            totalValues++;
            return true;
        }
        return false;
    }

    public int putAll(K key, Collection<V> values) {
        int added = 0;
        for (V v : values) {
            if (put(key, v)) added++;
        }
        return added;
    }

    public Collection<V> get(K key) {
        Collection<V> bucket = storage.get(key);
        return bucket == null ? Collections.emptyList() : Collections.unmodifiableCollection(bucket);
    }

    public boolean removeValue(K key, V value) {
        Collection<V> bucket = storage.get(key);
        if (bucket != null && bucket.remove(value)) {
            totalValues--;
            if (bucket.isEmpty()) {
                storage.remove(key);
            }
            return true;
        }
        return false;
    }

    public Collection<V> removeAll(K key) {
        Collection<V> removed = storage.remove(key);
        if (removed == null) {
            return Collections.emptyList();
        }
        totalValues -= removed.size();
        return Collections.unmodifiableCollection(removed);
    }

    public Set<K> keySet() {
        return Collections.unmodifiableSet(storage.keySet());
    }

    public int keyCount() {
        return storage.size();
    }

    public int totalValueCount() {
        return totalValues;
    }
}

package com.msp.cache.refpool;

import java.lang.ref.Reference;
import java.lang.ref.ReferenceQueue;
import java.lang.ref.SoftReference;
import java.lang.ref.WeakReference;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Memory-sensitive cache storing values behind {@link SoftReference} or {@link WeakReference}
 * with automatic {@link ReferenceQueue} expunging of GC-reclaimed entries.
 */
public final class SoftWeakReferenceCache<K, V> {

    public enum Strength { SOFT, WEAK }

    private interface KeyedRef<K, V> {
        K key();
        V get();
    }

    private static final class KeyedSoftRef<K, V> extends SoftReference<V> implements KeyedRef<K, V> {
        private final K key;
        KeyedSoftRef(K key, V value, ReferenceQueue<V> q) { super(value, q); this.key = key; }
        @Override public K key() { return key; }
    }

    private static final class KeyedWeakRef<K, V> extends WeakReference<V> implements KeyedRef<K, V> {
        private final K key;
        KeyedWeakRef(K key, V value, ReferenceQueue<V> q) { super(value, q); this.key = key; }
        @Override public K key() { return key; }
    }

    private final Strength strength;
    private final ConcurrentHashMap<K, KeyedRef<K, V>> map = new ConcurrentHashMap<>();
    private final ReferenceQueue<V> queue = new ReferenceQueue<>();

    public SoftWeakReferenceCache(Strength strength) {
        this.strength = Objects.requireNonNull(strength, "strength");
    }

    public void put(K key, V value) {
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(value, "value");
        expungeStaleEntries();
        KeyedRef<K, V> ref = strength == Strength.SOFT
                ? new KeyedSoftRef<>(key, value, queue)
                : new KeyedWeakRef<>(key, value, queue);
        map.put(key, ref);
    }

    public Optional<V> get(K key) {
        expungeStaleEntries();
        KeyedRef<K, V> ref = map.get(key);
        if (ref == null) return Optional.empty();
        V val = ref.get();
        if (val == null) {
            map.remove(key, ref);
            return Optional.empty();
        }
        return Optional.of(val);
    }

    public boolean remove(K key) {
        expungeStaleEntries();
        return map.remove(key) != null;
    }

    @SuppressWarnings("unchecked")
    public int expungeStaleEntries() {
        int removed = 0;
        Reference<? extends V> ref;
        while ((ref = queue.poll()) != null) {
            KeyedRef<K, V> kr = (KeyedRef<K, V>) ref;
            if (map.remove(kr.key(), kr)) removed++;
        }
        return removed;
    }

    public int approximateSize() {
        expungeStaleEntries();
        return map.size();
    }
}

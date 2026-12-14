package com.msp.cache.tiered;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Multi-tier L1 (bounded local LRU) + L2 (backing store) cache bridge with read promotion and coordinated invalidation (Pure Java 21).
 */
public final class TieredL1L2CacheBridge<K, V> {

    public interface BackingStore<K, V> {
        Optional<V> get(K key);
        void put(K key, V value);
        void remove(K key);
    }

    public record TierStats(long l1Hits, long l2Hits, long misses, long promotions, int l1Size) {
    }

    private final Map<K, V> l1;
    private final BackingStore<K, V> l2;
    private final AtomicLong l1Hits = new AtomicLong();
    private final AtomicLong l2Hits = new AtomicLong();
    private final AtomicLong misses = new AtomicLong();
    private final AtomicLong promotions = new AtomicLong();

    public TieredL1L2CacheBridge(int l1Capacity, BackingStore<K, V> l2Store) {
        if (l1Capacity < 1) throw new IllegalArgumentException("l1Capacity must be >= 1");
        this.l2 = Objects.requireNonNull(l2Store, "l2Store");
        this.l1 = new LinkedHashMap<>(16, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<K, V> eldest) {
                return size() > l1Capacity;
            }
        };
    }

    public static <K, V> BackingStore<K, V> inMemoryStore() {
        Map<K, V> map = new ConcurrentHashMap<>();
        return new BackingStore<>() {
            @Override public Optional<V> get(K key) { return Optional.ofNullable(map.get(key)); }
            @Override public void put(K key, V value) { map.put(key, value); }
            @Override public void remove(K key) { map.remove(key); }
        };
    }

    public synchronized Optional<V> get(K key) {
        Objects.requireNonNull(key, "key");
        V v1 = l1.get(key);
        if (v1 != null) {
            l1Hits.incrementAndGet();
            return Optional.of(v1);
        }
        Optional<V> v2 = l2.get(key);
        if (v2.isPresent()) {
            l2Hits.incrementAndGet();
            l1.put(key, v2.get());
            promotions.incrementAndGet();
            return v2;
        }
        misses.incrementAndGet();
        return Optional.empty();
    }

    public synchronized void put(K key, V value) {
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(value, "value");
        l2.put(key, value);
        l1.put(key, value);
    }

    public synchronized void invalidate(K key) {
        Objects.requireNonNull(key, "key");
        l1.remove(key);
        l2.remove(key);
    }

    public synchronized void invalidateL1Only(K key) {
        l1.remove(Objects.requireNonNull(key, "key"));
    }

    public synchronized TierStats stats() {
        return new TierStats(l1Hits.get(), l2Hits.get(), misses.get(), promotions.get(), l1.size());
    }
}

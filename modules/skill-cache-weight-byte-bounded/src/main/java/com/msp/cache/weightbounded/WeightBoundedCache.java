package com.msp.cache.weightbounded;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.ToLongFunction;

/**
 * Byte/weight-bounded LRU cache evicting least-recently-used entries until total weight fits within maxWeight (Pure Java 21).
 */
public final class WeightBoundedCache<K, V> {

    private record WeightedEntry<V>(V value, long weight) {
    }

    private final long maxWeight;
    private final ToLongFunction<V> weigher;
    private final LinkedHashMap<K, WeightedEntry<V>> map = new LinkedHashMap<>(16, 0.75f, true);
    private long currentWeight = 0;
    private long evictions = 0;

    public WeightBoundedCache(long maxWeight, ToLongFunction<V> weigher) {
        if (maxWeight < 1) throw new IllegalArgumentException("maxWeight must be >= 1");
        this.maxWeight = maxWeight;
        this.weigher = Objects.requireNonNull(weigher, "weigher");
    }

    /** Returns true if admitted, false if entry weight alone exceeds maxWeight. */
    public synchronized boolean put(K key, V value) {
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(value, "value");
        long w = weigher.applyAsLong(value);
        if (w < 0) throw new IllegalArgumentException("Negative weight: " + w);
        if (w > maxWeight) return false;

        WeightedEntry<V> prev = map.remove(key);
        if (prev != null) currentWeight -= prev.weight();

        while (currentWeight + w > maxWeight && !map.isEmpty()) {
            Iterator<Map.Entry<K, WeightedEntry<V>>> it = map.entrySet().iterator();
            Map.Entry<K, WeightedEntry<V>> eldest = it.next();
            it.remove();
            currentWeight -= eldest.getValue().weight();
            evictions++;
        }
        map.put(key, new WeightedEntry<>(value, w));
        currentWeight += w;
        return true;
    }

    public synchronized Optional<V> get(K key) {
        WeightedEntry<V> e = map.get(Objects.requireNonNull(key, "key"));
        return e == null ? Optional.empty() : Optional.of(e.value());
    }

    public synchronized boolean remove(K key) {
        WeightedEntry<V> removed = map.remove(Objects.requireNonNull(key, "key"));
        if (removed == null) return false;
        currentWeight -= removed.weight();
        return true;
    }

    public synchronized long currentWeight() {
        return currentWeight;
    }

    public synchronized long maxWeight() {
        return maxWeight;
    }

    public synchronized long evictions() {
        return evictions;
    }

    public synchronized int size() {
        return map.size();
    }
}

package com.msp.cache.arc;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Optional;

/**
 * Adaptive Replacement Cache (ARC) based on Megiddo &amp; Modha (FAST 2003).
 * <p>
 * Dynamically balances recency ({@code T1} live / {@code B1} ghost) and frequency
 * ({@code T2} live / {@code B2} ghost) via an adaptive split target {@code p in [0, capacity]}:
 * <ul>
 *     <li>A ghost hit in {@code B1} increases {@code p} to favor recency.</li>
 *     <li>A ghost hit in {@code B2} decreases {@code p} to favor frequency.</li>
 * </ul>
 * All operations run in O(1) time. Not thread-safe; wrap with external synchronization if shared.
 *
 * @param <K> cache key type (non-null)
 * @param <V> cache value type (non-null)
 */
public final class ArcCache<K, V> {

    private final int capacity;
    private final LinkedHashMap<K, V> t1;
    private final LinkedHashMap<K, V> t2;
    private final LinkedHashSet<K> b1;
    private final LinkedHashSet<K> b2;

    private int p;
    private long hits;
    private long misses;
    private long evictions;
    private long b1Hits;
    private long b2Hits;

    public ArcCache(int capacity) {
        if (capacity < 1) {
            throw new IllegalArgumentException("capacity must be >= 1, got: " + capacity);
        }
        this.capacity = capacity;
        this.t1 = new LinkedHashMap<>(capacity + 1, 0.75f, false);
        this.t2 = new LinkedHashMap<>(capacity + 1, 0.75f, false);
        this.b1 = new LinkedHashSet<>(capacity + 1);
        this.b2 = new LinkedHashSet<>(capacity + 1);
    }

    public Optional<V> get(K key) {
        Objects.requireNonNull(key, "key must not be null");
        V value = t1.remove(key);
        if (value != null) {
            t2.put(key, value);
            hits++;
            return Optional.of(value);
        }
        value = t2.remove(key);
        if (value != null) {
            t2.put(key, value);
            hits++;
            return Optional.of(value);
        }
        misses++;
        return Optional.empty();
    }

    public Optional<V> put(K key, V value) {
        Objects.requireNonNull(key, "key must not be null");
        Objects.requireNonNull(value, "value must not be null");

        // Case 1: Cache hit in T1 or T2 -> promote/refresh in T2
        V existing = t1.remove(key);
        if (existing != null) {
            t2.put(key, value);
            return Optional.of(existing);
        }
        existing = t2.remove(key);
        if (existing != null) {
            t2.put(key, value);
            return Optional.of(existing);
        }

        // Case 2: Ghost hit in B1 (recency) -> increase target p
        if (b1.contains(key)) {
            b1Hits++;
            int delta = (b1.size() >= b2.size()) ? 1 : (b2.size() / b1.size());
            p = Math.min(capacity, p + delta);
            replace(false);
            b1.remove(key);
            t2.put(key, value);
            return Optional.empty();
        }

        // Case 3: Ghost hit in B2 (frequency) -> decrease target p
        if (b2.contains(key)) {
            b2Hits++;
            int delta = (b2.size() >= b1.size()) ? 1 : (b1.size() / b2.size());
            p = Math.max(0, p - delta);
            replace(true);
            b2.remove(key);
            t2.put(key, value);
            return Optional.empty();
        }

        // Case 4: Complete miss (not in T1, T2, B1, B2)
        int l1Size = t1.size() + b1.size();
        if (l1Size == capacity) {
            if (t1.size() < capacity) {
                removeLru(b1);
                replace(false);
            } else {
                removeLruKey(t1);
                evictions++;
            }
        } else if (l1Size < capacity) {
            int total = t1.size() + t2.size() + b1.size() + b2.size();
            if (total >= capacity) {
                if (total == 2 * capacity) {
                    removeLru(b2);
                }
                replace(false);
            }
        }

        t1.put(key, value);
        return Optional.empty();
    }

    public Optional<V> invalidate(K key) {
        Objects.requireNonNull(key, "key must not be null");
        V removed = t1.remove(key);
        if (removed != null) {
            return Optional.of(removed);
        }
        removed = t2.remove(key);
        if (removed != null) {
            return Optional.of(removed);
        }
        b1.remove(key);
        b2.remove(key);
        return Optional.empty();
    }

    public boolean containsKey(K key) {
        Objects.requireNonNull(key, "key must not be null");
        return t1.containsKey(key) || t2.containsKey(key);
    }

    public int size() {
        return t1.size() + t2.size();
    }

    public int capacity() {
        return capacity;
    }

    public int targetP() {
        return p;
    }

    public void clear() {
        t1.clear();
        t2.clear();
        b1.clear();
        b2.clear();
        p = 0;
        hits = 0;
        misses = 0;
        evictions = 0;
        b1Hits = 0;
        b2Hits = 0;
    }

    public ArcCacheStats stats() {
        return new ArcCacheStats(
                hits,
                misses,
                evictions,
                b1Hits,
                b2Hits,
                size(),
                t1.size(),
                t2.size(),
                b1.size(),
                b2.size(),
                p
        );
    }

    private void replace(boolean inB2) {
        if (!t1.isEmpty() && (t1.size() > p || (inB2 && t1.size() == p))) {
            K evicted = removeLruKey(t1);
            if (evicted != null) {
                b1.add(evicted);
                evictions++;
            }
        } else if (!t2.isEmpty()) {
            K evicted = removeLruKey(t2);
            if (evicted != null) {
                b2.add(evicted);
                evictions++;
            }
        } else if (!t1.isEmpty()) {
            K evicted = removeLruKey(t1);
            if (evicted != null) {
                b1.add(evicted);
                evictions++;
            }
        }
    }

    private static <K, V> K removeLruKey(LinkedHashMap<K, V> map) {
        Iterator<K> it = map.keySet().iterator();
        if (!it.hasNext()) {
            return null;
        }
        K first = it.next();
        it.remove();
        return first;
    }

    private static <K> void removeLru(LinkedHashSet<K> set) {
        Iterator<K> it = set.iterator();
        if (it.hasNext()) {
            it.next();
            it.remove();
        }
    }
}

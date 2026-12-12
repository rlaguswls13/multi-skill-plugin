package com.msp.cache.twoqueue;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Optional;

/**
 * 2Q (Two-Queue) scan-resistant cache eviction engine (Johnson &amp; Shasha, VLDB 1994).
 * <p>
 * Maintains three queues:
 * <ul>
 *     <li><b>{@code A1in} (FIFO, default 25%)</b>: holds newly inserted keys on their first access.</li>
 *     <li><b>{@code A1out} (Ghost FIFO, default 50%)</b>: remembers keys recently evicted from {@code A1in}.</li>
 *     <li><b>{@code Am} (LRU, default 75%)</b>: holds warm/hot entries promoted only upon a second access
 *     (either a hit while resident in {@code A1in} or a re-insertion matching a ghost key in {@code A1out}).</li>
 * </ul>
 * All operations run in O(1) time. Not thread-safe; wrap with external synchronization if shared.
 *
 * @param <K> cache key type (non-null)
 * @param <V> cache value type (non-null)
 */
public final class TwoQueueCache<K, V> {

    private static final double DEFAULT_KIN_RATIO = 0.25;
    private static final double DEFAULT_KOUT_RATIO = 0.50;

    private final int capacity;
    private final int a1InCapacity;
    private final int a1OutCapacity;
    private final int amCapacity;

    private final LinkedHashMap<K, V> a1In;
    private final LinkedHashSet<K> a1Out;
    private final LinkedHashMap<K, V> am;

    private long hits;
    private long misses;
    private long evictions;
    private long promotions;
    private long ghostHits;

    public TwoQueueCache(int capacity) {
        this(capacity, DEFAULT_KIN_RATIO, DEFAULT_KOUT_RATIO);
    }

    public TwoQueueCache(int capacity, double kinRatio, double koutRatio) {
        if (capacity < 1) {
            throw new IllegalArgumentException("capacity must be >= 1, got: " + capacity);
        }
        if (kinRatio <= 0.0 || kinRatio >= 1.0) {
            throw new IllegalArgumentException("kinRatio must be in (0.0, 1.0), got: " + kinRatio);
        }
        if (koutRatio <= 0.0) {
            throw new IllegalArgumentException("koutRatio must be > 0.0, got: " + koutRatio);
        }
        this.capacity = capacity;
        if (capacity == 1) {
            this.a1InCapacity = 1;
            this.amCapacity = 0;
        } else {
            int kin = Math.max(1, (int) Math.round(capacity * kinRatio));
            if (kin >= capacity) {
                kin = capacity - 1;
            }
            this.a1InCapacity = kin;
            this.amCapacity = capacity - kin;
        }
        this.a1OutCapacity = Math.max(1, (int) Math.round(capacity * koutRatio));

        this.a1In = new LinkedHashMap<>(a1InCapacity + 1, 0.75f, false);
        this.a1Out = new LinkedHashSet<>(a1OutCapacity + 1);
        this.am = new LinkedHashMap<>(Math.max(1, amCapacity) + 1, 0.75f, false);
    }

    public Optional<V> get(K key) {
        Objects.requireNonNull(key, "key must not be null");
        V amVal = am.remove(key);
        if (amVal != null) {
            am.put(key, amVal);
            hits++;
            return Optional.of(amVal);
        }
        V a1Val = a1In.get(key);
        if (a1Val != null) {
            hits++;
            if (amCapacity > 0) {
                a1In.remove(key);
                insertIntoAm(key, a1Val);
                promotions++;
            }
            return Optional.of(a1Val);
        }
        misses++;
        return Optional.empty();
    }

    public Optional<V> put(K key, V value) {
        Objects.requireNonNull(key, "key must not be null");
        Objects.requireNonNull(value, "value must not be null");

        V existingAm = am.remove(key);
        if (existingAm != null) {
            am.put(key, value);
            return Optional.of(existingAm);
        }
        if (a1In.containsKey(key)) {
            V prev = a1In.put(key, value);
            return Optional.ofNullable(prev);
        }

        // Re-access of a ghost key in A1out -> promote directly to Am
        if (amCapacity > 0 && a1Out.remove(key)) {
            ghostHits++;
            promotions++;
            insertIntoAm(key, value);
            return Optional.empty();
        }

        // Brand-new key -> insert into A1in FIFO
        makeRoomForA1In();
        a1In.put(key, value);
        return Optional.empty();
    }

    public Optional<V> invalidate(K key) {
        Objects.requireNonNull(key, "key must not be null");
        V removed = am.remove(key);
        if (removed != null) {
            return Optional.of(removed);
        }
        removed = a1In.remove(key);
        if (removed != null) {
            return Optional.of(removed);
        }
        a1Out.remove(key);
        return Optional.empty();
    }

    public boolean containsKey(K key) {
        Objects.requireNonNull(key, "key must not be null");
        return am.containsKey(key) || a1In.containsKey(key);
    }

    public int size() {
        return a1In.size() + am.size();
    }

    public int capacity() {
        return capacity;
    }

    public void clear() {
        a1In.clear();
        a1Out.clear();
        am.clear();
        hits = 0;
        misses = 0;
        evictions = 0;
        promotions = 0;
        ghostHits = 0;
    }

    public TwoQueueCacheStats stats() {
        return new TwoQueueCacheStats(
                hits,
                misses,
                evictions,
                promotions,
                ghostHits,
                size(),
                a1In.size(),
                a1Out.size(),
                am.size()
        );
    }

    private void insertIntoAm(K key, V value) {
        while (am.size() >= amCapacity || size() >= capacity) {
            if (!am.isEmpty() && am.size() >= amCapacity) {
                removeOldest(am);
                evictions++;
            } else if (!a1In.isEmpty()) {
                K evicted = removeOldest(a1In);
                if (evicted != null) {
                    recordGhost(evicted);
                    evictions++;
                }
            } else if (!am.isEmpty()) {
                removeOldest(am);
                evictions++;
            } else {
                break;
            }
        }
        am.put(key, value);
    }

    private void makeRoomForA1In() {
        while (a1In.size() >= a1InCapacity || size() >= capacity) {
            if (a1In.size() >= a1InCapacity && !a1In.isEmpty()) {
                K evicted = removeOldest(a1In);
                if (evicted != null) {
                    recordGhost(evicted);
                    evictions++;
                }
            } else if (!am.isEmpty()) {
                removeOldest(am);
                evictions++;
            } else if (!a1In.isEmpty()) {
                K evicted = removeOldest(a1In);
                if (evicted != null) {
                    recordGhost(evicted);
                    evictions++;
                }
            } else {
                break;
            }
        }
    }

    private void recordGhost(K key) {
        a1Out.remove(key);
        while (a1Out.size() >= a1OutCapacity) {
            Iterator<K> it = a1Out.iterator();
            if (it.hasNext()) {
                it.next();
                it.remove();
            } else {
                break;
            }
        }
        a1Out.add(key);
    }

    private static <K, V> K removeOldest(LinkedHashMap<K, V> map) {
        Iterator<K> it = map.keySet().iterator();
        if (!it.hasNext()) {
            return null;
        }
        K first = it.next();
        it.remove();
        return first;
    }
}

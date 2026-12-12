package com.msp.cache.clockpro;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Circular-hand CLOCK-Pro (Second-Chance Pro) cache eviction engine (Jiang, Chen &amp; Zhang, USENIX 2005).
 * <p>
 * Tracks resident {@code HOT} and {@code COLD} entries plus non-resident {@code TEST} ghost entries
 * on a single circular doubly-linked ring swept by three hands ({@code handHot}, {@code handCold}, {@code handTest}):
 * <ul>
 *     <li>Cache hits only flip a boolean reference bit ({@code referenced = true}) — zero list mutations on read.</li>
 *     <li>Unreferenced {@code COLD} entries are evicted to {@code TEST}; referenced {@code COLD} entries earn a
 *     second chance and promote to {@code HOT}.</li>
 *     <li>Re-accessing a {@code TEST} ghost key promotes it directly to {@code HOT} and adapts {@code coldTarget}.</li>
 * </ul>
 * All operations run in O(1) amortized time. Not thread-safe; wrap with external synchronization if shared.
 *
 * @param <K> cache key type (non-null)
 * @param <V> cache value type (non-null)
 */
public final class ClockProCache<K, V> {

    private enum State {
        HOT,
        COLD,
        TEST
    }

    private static final class Entry<K, V> {
        final K key;
        V value;
        State state;
        boolean referenced;
        Entry<K, V> prev;
        Entry<K, V> next;

        Entry(K key, V value, State state) {
            this.key = key;
            this.value = value;
            this.state = state;
            this.referenced = false;
        }
    }

    private final int capacity;
    private final Map<K, Entry<K, V>> map;

    private Entry<K, V> handHot;
    private Entry<K, V> handCold;
    private Entry<K, V> handTest;

    private int coldTarget;
    private int hotSize;
    private int coldSize;
    private int testSize;

    private long hits;
    private long misses;
    private long evictions;
    private long secondChances;
    private long promotions;
    private long demotions;

    public ClockProCache(int capacity) {
        if (capacity < 1) {
            throw new IllegalArgumentException("capacity must be >= 1, got: " + capacity);
        }
        this.capacity = capacity;
        this.coldTarget = Math.max(1, capacity / 2);
        this.map = new HashMap<>(capacity * 3);
    }

    public Optional<V> get(K key) {
        Objects.requireNonNull(key, "key must not be null");
        Entry<K, V> entry = map.get(key);
        if (entry == null || entry.state == State.TEST) {
            misses++;
            return Optional.empty();
        }
        entry.referenced = true;
        hits++;
        return Optional.of(entry.value);
    }

    public Optional<V> put(K key, V value) {
        Objects.requireNonNull(key, "key must not be null");
        Objects.requireNonNull(value, "value must not be null");

        Entry<K, V> existing = map.get(key);
        if (existing != null && existing.state != State.TEST) {
            V prev = existing.value;
            existing.value = value;
            existing.referenced = true;
            return Optional.of(prev);
        }

        if (existing != null) {
            // Ghost hit in TEST -> increase coldTarget, promote directly to HOT
            coldTarget = Math.min(capacity, coldTarget + 1);
            removeFromRing(existing);
            testSize--;

            evictIfFull();

            existing.value = value;
            existing.referenced = false;
            if (capacity == 1) {
                existing.state = State.COLD;
                coldSize++;
            } else {
                existing.state = State.HOT;
                hotSize++;
                promotions++;
            }
            insertBeforeHandHot(existing);

            while (hotSize > maxHotCapacity()) {
                runHandHot();
            }
            return Optional.empty();
        }

        // Brand-new key -> insert as COLD
        evictIfFull();
        Entry<K, V> node = new Entry<>(key, value, State.COLD);
        map.put(key, node);
        coldSize++;
        insertBeforeHandHot(node);
        trimTestEntries();
        return Optional.empty();
    }

    public Optional<V> invalidate(K key) {
        Objects.requireNonNull(key, "key must not be null");
        Entry<K, V> entry = map.remove(key);
        if (entry == null) {
            return Optional.empty();
        }
        V prev = entry.value;
        switch (entry.state) {
            case HOT -> hotSize--;
            case COLD -> coldSize--;
            case TEST -> testSize--;
        }
        removeFromRing(entry);
        return Optional.ofNullable(prev);
    }

    public boolean containsKey(K key) {
        Objects.requireNonNull(key, "key must not be null");
        Entry<K, V> entry = map.get(key);
        return entry != null && entry.state != State.TEST;
    }

    public int size() {
        return hotSize + coldSize;
    }

    public int capacity() {
        return capacity;
    }

    public int coldTarget() {
        return coldTarget;
    }

    public void clear() {
        map.clear();
        handHot = null;
        handCold = null;
        handTest = null;
        coldTarget = Math.max(1, capacity / 2);
        hotSize = 0;
        coldSize = 0;
        testSize = 0;
        hits = 0;
        misses = 0;
        evictions = 0;
        secondChances = 0;
        promotions = 0;
        demotions = 0;
    }

    public ClockProCacheStats stats() {
        return new ClockProCacheStats(
                hits,
                misses,
                evictions,
                secondChances,
                promotions,
                demotions,
                size(),
                hotSize,
                coldSize,
                testSize
        );
    }

    private int maxHotCapacity() {
        return Math.max(0, capacity - coldTarget);
    }

    private void evictIfFull() {
        while (size() >= capacity) {
            runHandCold();
        }
    }

    private void runHandCold() {
        if (handCold == null) {
            return;
        }
        int resident = size();
        while (size() >= resident && resident > 0) {
            if (coldSize == 0) {
                runHandHot();
                if (coldSize == 0) {
                    return;
                }
            }
            Entry<K, V> cur = handCold;
            if (cur.state == State.COLD) {
                if (cur.referenced) {
                    cur.referenced = false;
                    secondChances++;
                    if (capacity > 1) {
                        cur.state = State.HOT;
                        coldSize--;
                        hotSize++;
                        promotions++;
                        handCold = cur.next;
                        while (hotSize > maxHotCapacity()) {
                            runHandHot();
                        }
                    } else {
                        handCold = cur.next;
                    }
                } else {
                    cur.value = null;
                    cur.state = State.TEST;
                    coldSize--;
                    testSize++;
                    evictions++;
                    handCold = cur.next;
                    trimTestEntries();
                    return;
                }
            } else {
                handCold = cur.next;
            }
        }
    }

    private void runHandHot() {
        if (handHot == null || hotSize == 0) {
            return;
        }
        while (hotSize > 0) {
            Entry<K, V> cur = handHot;
            if (cur.state == State.HOT) {
                if (cur.referenced) {
                    cur.referenced = false;
                    secondChances++;
                    handHot = cur.next;
                } else {
                    cur.state = State.COLD;
                    hotSize--;
                    coldSize++;
                    demotions++;
                    handHot = cur.next;
                    return;
                }
            } else if (cur.state == State.TEST) {
                map.remove(cur.key);
                testSize--;
                coldTarget = Math.max(1, coldTarget - 1);
                removeFromRing(cur);
                if (handHot == null) {
                    return;
                }
            } else {
                handHot = cur.next;
            }
        }
    }

    private void trimTestEntries() {
        while (testSize > capacity && handTest != null) {
            Entry<K, V> cur = handTest;
            if (cur.state == State.TEST) {
                map.remove(cur.key);
                testSize--;
                coldTarget = Math.max(1, coldTarget - 1);
                removeFromRing(cur);
            } else {
                handTest = cur.next;
            }
        }
    }

    private void insertBeforeHandHot(Entry<K, V> node) {
        if (handHot == null) {
            node.prev = node;
            node.next = node;
            handHot = node;
            handCold = node;
            handTest = node;
            return;
        }
        Entry<K, V> prev = handHot.prev;
        prev.next = node;
        node.prev = prev;
        node.next = handHot;
        handHot.prev = node;
    }

    private void removeFromRing(Entry<K, V> node) {
        if (node.next == node) {
            handHot = null;
            handCold = null;
            handTest = null;
        } else {
            Entry<K, V> next = node.next;
            Entry<K, V> prev = node.prev;
            prev.next = next;
            next.prev = prev;
            if (handHot == node) {
                handHot = next;
            }
            if (handCold == node) {
                handCold = next;
            }
            if (handTest == node) {
                handTest = next;
            }
        }
        node.prev = null;
        node.next = null;
    }
}

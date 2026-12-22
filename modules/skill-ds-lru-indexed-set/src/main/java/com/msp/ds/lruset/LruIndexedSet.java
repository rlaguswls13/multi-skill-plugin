package com.msp.ds.lruset;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Bounded O(1) LRU Set maintaining recency order, supporting explicit promotion ({@link #touch}),
 * eviction notifications, and most-recent-first iteration.
 */
public final class LruIndexedSet<E> {

    private final int maxCapacity;
    private final LinkedHashMap<E, Boolean> map;

    public LruIndexedSet(int maxCapacity) {
        if (maxCapacity <= 0) {
            throw new IllegalArgumentException("maxCapacity must be positive");
        }
        this.maxCapacity = maxCapacity;
        this.map = new LinkedHashMap<>(16, 0.75f, true);
    }

    public synchronized Optional<E> add(E element) {
        Objects.requireNonNull(element, "element cannot be null");
        if (map.containsKey(element)) {
            map.get(element); // promote
            return Optional.empty();
        }
        E evicted = null;
        if (map.size() >= maxCapacity) {
            var it = map.keySet().iterator();
            if (it.hasNext()) {
                evicted = it.next();
                it.remove();
            }
        }
        map.put(element, Boolean.TRUE);
        return Optional.ofNullable(evicted);
    }

    public synchronized boolean touch(E element) {
        return map.get(element) != null;
    }

    public synchronized boolean contains(E element) {
        return map.containsKey(element);
    }

    public synchronized boolean remove(E element) {
        return map.remove(element) != null;
    }

    public synchronized int size() {
        return map.size();
    }

    public synchronized List<E> toListMostRecentFirst() {
        List<E> list = new ArrayList<>(map.keySet());
        Collections.reverse(list);
        return List.copyOf(list);
    }
}

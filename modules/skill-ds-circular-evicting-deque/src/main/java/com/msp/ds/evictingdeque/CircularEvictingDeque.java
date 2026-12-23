package com.msp.ds.evictingdeque;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Fixed-capacity O(1) circular ring deque that automatically evicts the oldest element when full.
 */
public final class CircularEvictingDeque<E> {

    private final Object[] ring;
    private int head = 0;
    private int size = 0;
    private long evictedCount = 0;

    public CircularEvictingDeque(int capacity) {
        if (capacity <= 0) throw new IllegalArgumentException("capacity must be > 0");
        this.ring = new Object[capacity];
    }

    @SuppressWarnings("unchecked")
    public synchronized Optional<E> offerLast(E element) {
        Objects.requireNonNull(element, "element must not be null");
        E evicted = null;
        if (size == ring.length) {
            evicted = (E) ring[head];
            ring[head] = element;
            head = (head + 1) % ring.length;
            evictedCount++;
        } else {
            int tail = (head + size) % ring.length;
            ring[tail] = element;
            size++;
        }
        return Optional.ofNullable(evicted);
    }

    @SuppressWarnings("unchecked")
    public synchronized Optional<E> pollFirst() {
        if (size == 0) return Optional.empty();
        E val = (E) ring[head];
        ring[head] = null;
        head = (head + 1) % ring.length;
        size--;
        return Optional.of(val);
    }

    @SuppressWarnings("unchecked")
    public synchronized List<E> toList() {
        List<E> out = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            out.add((E) ring[(head + i) % ring.length]);
        }
        return List.copyOf(out);
    }

    public synchronized int size() {
        return size;
    }

    public int capacity() {
        return ring.length;
    }

    public synchronized long evictedCount() {
        return evictedCount;
    }
}

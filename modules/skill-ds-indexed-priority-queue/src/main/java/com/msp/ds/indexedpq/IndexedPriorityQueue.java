package com.msp.ds.indexedpq;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Pure Java Indexed Min-Priority Queue supporting O(log n) {@link #put(Object, Comparable)}
 * (insert or priority update), {@link #remove(Object)}, and {@link #pollMin()}.
 */
public final class IndexedPriorityQueue<K, P extends Comparable<P>> {

    public record Entry<K, P>(K key, P priority) {}

    private final List<Entry<K, P>> heap = new ArrayList<>();
    private final Map<K, Integer> positions = new HashMap<>();

    public void put(K key, P priority) {
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(priority, "priority");
        Integer pos = positions.get(key);
        if (pos == null) {
            int idx = heap.size();
            heap.add(new Entry<>(key, priority));
            positions.put(key, idx);
            siftUp(idx);
        } else {
            P old = heap.get(pos).priority();
            heap.set(pos, new Entry<>(key, priority));
            int cmp = priority.compareTo(old);
            if (cmp < 0) siftUp(pos);
            else if (cmp > 0) siftDown(pos);
        }
    }

    public Optional<Entry<K, P>> peekMin() {
        return heap.isEmpty() ? Optional.empty() : Optional.of(heap.get(0));
    }

    public Optional<Entry<K, P>> pollMin() {
        if (heap.isEmpty()) return Optional.empty();
        Entry<K, P> min = heap.get(0);
        removeAt(0);
        return Optional.of(min);
    }

    public boolean remove(K key) {
        Integer pos = positions.get(key);
        if (pos == null) return false;
        removeAt(pos);
        return true;
    }

    public boolean contains(K key) { return positions.containsKey(key); }
    public int size() { return heap.size(); }
    public boolean isEmpty() { return heap.isEmpty(); }

    private void removeAt(int idx) {
        int lastIdx = heap.size() - 1;
        Entry<K, P> removed = heap.get(idx);
        positions.remove(removed.key());
        if (idx == lastIdx) {
            heap.remove(lastIdx);
            return;
        }
        Entry<K, P> last = heap.remove(lastIdx);
        heap.set(idx, last);
        positions.put(last.key(), idx);
        siftUp(idx);
        siftDown(positions.get(last.key()));
    }

    private void siftUp(int i) {
        while (i > 0) {
            int p = (i - 1) >>> 1;
            if (heap.get(i).priority().compareTo(heap.get(p).priority()) < 0) {
                swap(i, p);
                i = p;
            } else break;
        }
    }

    private void siftDown(int i) {
        int n = heap.size();
        while (true) {
            int left = 2 * i + 1;
            int right = left + 1;
            int smallest = i;
            if (left < n && heap.get(left).priority().compareTo(heap.get(smallest).priority()) < 0) smallest = left;
            if (right < n && heap.get(right).priority().compareTo(heap.get(smallest).priority()) < 0) smallest = right;
            if (smallest != i) {
                swap(i, smallest);
                i = smallest;
            } else break;
        }
    }

    private void swap(int a, int b) {
        Entry<K, P> ea = heap.get(a);
        Entry<K, P> eb = heap.get(b);
        heap.set(a, eb);
        heap.set(b, ea);
        positions.put(eb.key(), a);
        positions.put(ea.key(), b);
    }
}

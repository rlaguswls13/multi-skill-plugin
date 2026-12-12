package com.msp.cache.wtinylfu;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Caffeine-inspired Window TinyLFU (W-TinyLFU) cache eviction engine in pure Java 21.
 * <p>
 * Architecture:
 * <ul>
 *     <li><b>Window LRU (~1% default)</b>: absorbs recency bursts before entries face frequency admission.</li>
 *     <li><b>4-bit Count-Min Sketch</b>: estimates historical access frequency (0..15) with periodic halving/reset.</li>
 *     <li><b>Main SLRU (Probation 20% + Protected 80%)</b>: retains high-frequency working sets; candidates evicted
 *     from Window are admitted to Probation only if their estimated frequency exceeds the Main LRU victim's frequency.</li>
 * </ul>
 * All operations run in O(1) amortized time. Not thread-safe; wrap with external synchronization if shared.
 *
 * @param <K> cache key type (non-null)
 * @param <V> cache value type (non-null)
 */
public final class WTinyLfuCache<K, V> {

    private static final double DEFAULT_WINDOW_RATIO = 0.01;
    private static final double DEFAULT_PROTECTED_RATIO = 0.80;

    private enum Segment {
        WINDOW,
        PROBATION,
        PROTECTED
    }

    private static final class Node<K, V> {
        final K key;
        V value;
        Segment segment;
        Node<K, V> prev;
        Node<K, V> next;

        Node(K key, V value, Segment segment) {
            this.key = key;
            this.value = value;
            this.segment = segment;
        }
    }

    private static final class LruList<K, V> {
        private Node<K, V> head; // LRU (eviction side)
        private Node<K, V> tail; // MRU (insertion side)
        private int size;

        void addLast(Node<K, V> node) {
            node.prev = tail;
            node.next = null;
            if (tail == null) {
                head = node;
            } else {
                tail.next = node;
            }
            tail = node;
            size++;
        }

        void moveToLast(Node<K, V> node) {
            if (node == tail) {
                return;
            }
            remove(node);
            addLast(node);
        }

        Node<K, V> peekFirst() {
            return head;
        }

        Node<K, V> pollFirst() {
            if (head == null) {
                return null;
            }
            Node<K, V> first = head;
            remove(first);
            return first;
        }

        void remove(Node<K, V> node) {
            if (node.prev != null) {
                node.prev.next = node.next;
            } else {
                head = node.next;
            }
            if (node.next != null) {
                node.next.prev = node.prev;
            } else {
                tail = node.prev;
            }
            node.prev = null;
            node.next = null;
            size--;
        }

        void clear() {
            head = null;
            tail = null;
            size = 0;
        }

        int size() {
            return size;
        }

        boolean isEmpty() {
            return size == 0;
        }
    }

    private final int capacity;
    private final int windowCapacity;
    private final int mainCapacity;
    private final int protectedCapacity;

    private final Map<K, Node<K, V>> map;
    private final LruList<K, V> window;
    private final LruList<K, V> probation;
    private final LruList<K, V> protectedSpace;
    private final FrequencySketch sketch;

    private long hits;
    private long misses;
    private long evictions;
    private long admissions;
    private long rejections;

    public WTinyLfuCache(int capacity) {
        this(capacity, DEFAULT_WINDOW_RATIO, DEFAULT_PROTECTED_RATIO);
    }

    public WTinyLfuCache(int capacity, double windowRatio, double protectedRatio) {
        if (capacity < 1) {
            throw new IllegalArgumentException("capacity must be >= 1, got: " + capacity);
        }
        if (windowRatio <= 0.0 || windowRatio >= 1.0) {
            throw new IllegalArgumentException("windowRatio must be in (0.0, 1.0), got: " + windowRatio);
        }
        if (protectedRatio < 0.0 || protectedRatio >= 1.0) {
            throw new IllegalArgumentException("protectedRatio must be in [0.0, 1.0), got: " + protectedRatio);
        }
        this.capacity = capacity;
        if (capacity == 1) {
            this.windowCapacity = 1;
            this.mainCapacity = 0;
            this.protectedCapacity = 0;
        } else {
            int w = Math.max(1, (int) Math.round(capacity * windowRatio));
            if (w >= capacity) {
                w = capacity - 1;
            }
            this.windowCapacity = w;
            this.mainCapacity = capacity - w;
            int prot = (int) Math.floor(this.mainCapacity * protectedRatio);
            if (this.mainCapacity >= 2 && prot >= this.mainCapacity) {
                prot = this.mainCapacity - 1;
            } else if (this.mainCapacity == 1) {
                prot = 0;
            }
            this.protectedCapacity = prot;
        }

        this.map = new HashMap<>(capacity * 2);
        this.window = new LruList<>();
        this.probation = new LruList<>();
        this.protectedSpace = new LruList<>();
        this.sketch = new FrequencySketch(capacity);
    }

    public Optional<V> get(K key) {
        Objects.requireNonNull(key, "key must not be null");
        sketch.increment(key);
        Node<K, V> node = map.get(key);
        if (node == null) {
            misses++;
            return Optional.empty();
        }
        hits++;
        onAccess(node);
        return Optional.of(node.value);
    }

    public Optional<V> put(K key, V value) {
        Objects.requireNonNull(key, "key must not be null");
        Objects.requireNonNull(value, "value must not be null");
        sketch.increment(key);

        Node<K, V> existing = map.get(key);
        if (existing != null) {
            V prev = existing.value;
            existing.value = value;
            onAccess(existing);
            return Optional.of(prev);
        }

        Node<K, V> node = new Node<>(key, value, Segment.WINDOW);
        map.put(key, node);
        window.addLast(node);

        if (window.size() > windowCapacity) {
            evictFromWindow();
        }
        return Optional.empty();
    }

    public Optional<V> invalidate(K key) {
        Objects.requireNonNull(key, "key must not be null");
        Node<K, V> node = map.remove(key);
        if (node == null) {
            return Optional.empty();
        }
        removeFromSegment(node);
        return Optional.of(node.value);
    }

    public boolean containsKey(K key) {
        Objects.requireNonNull(key, "key must not be null");
        return map.containsKey(key);
    }

    public int frequencyEstimate(K key) {
        Objects.requireNonNull(key, "key must not be null");
        return sketch.frequency(key);
    }

    public int size() {
        return map.size();
    }

    public int capacity() {
        return capacity;
    }

    public void clear() {
        map.clear();
        window.clear();
        probation.clear();
        protectedSpace.clear();
        sketch.clear();
        hits = 0;
        misses = 0;
        evictions = 0;
        admissions = 0;
        rejections = 0;
    }

    public WTinyLfuCacheStats stats() {
        return new WTinyLfuCacheStats(
                hits,
                misses,
                evictions,
                admissions,
                rejections,
                sketch.resetCount(),
                map.size(),
                window.size(),
                probation.size(),
                protectedSpace.size()
        );
    }

    private void onAccess(Node<K, V> node) {
        switch (node.segment) {
            case WINDOW -> window.moveToLast(node);
            case PROTECTED -> protectedSpace.moveToLast(node);
            case PROBATION -> {
                if (protectedCapacity > 0) {
                    probation.remove(node);
                    node.segment = Segment.PROTECTED;
                    protectedSpace.addLast(node);
                    if (protectedSpace.size() > protectedCapacity) {
                        Node<K, V> demoted = protectedSpace.pollFirst();
                        if (demoted != null) {
                            demoted.segment = Segment.PROBATION;
                            probation.addLast(demoted);
                        }
                    }
                } else {
                    probation.moveToLast(node);
                }
            }
        }
    }

    private void evictFromWindow() {
        Node<K, V> candidate = window.pollFirst();
        if (candidate == null) {
            return;
        }
        if (mainCapacity == 0) {
            map.remove(candidate.key);
            evictions++;
            return;
        }

        int mainSize = probation.size() + protectedSpace.size();
        if (mainSize < mainCapacity) {
            candidate.segment = Segment.PROBATION;
            probation.addLast(candidate);
            admissions++;
            return;
        }

        Node<K, V> victim = !probation.isEmpty() ? probation.peekFirst() : protectedSpace.peekFirst();
        if (victim == null) {
            candidate.segment = Segment.PROBATION;
            probation.addLast(candidate);
            admissions++;
            return;
        }

        int candidateFreq = sketch.frequency(candidate.key);
        int victimFreq = sketch.frequency(victim.key);

        if (candidateFreq > victimFreq) {
            removeFromSegment(victim);
            map.remove(victim.key);
            evictions++;

            candidate.segment = Segment.PROBATION;
            probation.addLast(candidate);
            admissions++;
        } else {
            map.remove(candidate.key);
            evictions++;
            rejections++;
        }
    }

    private void removeFromSegment(Node<K, V> node) {
        switch (node.segment) {
            case WINDOW -> window.remove(node);
            case PROBATION -> probation.remove(node);
            case PROTECTED -> protectedSpace.remove(node);
        }
    }
}

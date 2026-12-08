package com.msp.cache.s3fifo;

import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * S3-FIFO (Simple, Scalable, Scan-resistant FIFO) cache eviction engine.
 * <p>
 * Maintains three FIFO queues:
 * <ul>
 *     <li><b>Small queue (~10% capacity)</b>: filters out one-hit wonders and sequential scan traffic.</li>
 *     <li><b>Main queue (~90% capacity)</b>: retains frequently accessed entries using a capped 2-bit frequency counter (0..3).</li>
 *     <li><b>Ghost queue</b>: tracks recently evicted keys from the small queue so re-referenced keys are promoted directly to the main queue.</li>
 * </ul>
 * All operations ({@link #get}, {@link #put}, {@link #invalidate}) run in O(1) amortized time.
 * This implementation is not thread-safe; wrap with external synchronization for concurrent access.
 *
 * @param <K> cache key type (non-null)
 * @param <V> cache value type (non-null)
 */
public final class S3FifoCache<K, V> {

    private static final double DEFAULT_SMALL_RATIO = 0.10;
    private static final int MAX_FREQ = 3;

    private enum QueueType {
        SMALL,
        MAIN
    }

    private static final class Node<K, V> {
        final K key;
        V value;
        int freq;
        QueueType queueType;
        Node<K, V> prev;
        Node<K, V> next;

        Node(K key, V value, QueueType queueType) {
            this.key = key;
            this.value = value;
            this.freq = 0;
            this.queueType = queueType;
        }
    }

    private static final class FifoQueue<K, V> {
        private Node<K, V> head; // oldest (eviction side)
        private Node<K, V> tail; // newest (insertion side)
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

        Node<K, V> pollFirst() {
            if (head == null) {
                return null;
            }
            Node<K, V> first = head;
            head = first.next;
            if (head == null) {
                tail = null;
            } else {
                head.prev = null;
            }
            first.prev = null;
            first.next = null;
            size--;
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
    private final int smallCapacity;
    private final int mainCapacity;
    private final int ghostCapacity;

    private final Map<K, Node<K, V>> map;
    private final FifoQueue<K, V> smallQueue = new FifoQueue<>();
    private final FifoQueue<K, V> mainQueue = new FifoQueue<>();
    private final LinkedHashSet<K> ghostQueue = new LinkedHashSet<>();

    private long hits;
    private long misses;
    private long evictions;
    private long promotions;
    private long ghostHits;

    /**
     * Creates an S3-FIFO cache with the default 10% small queue / 90% main queue split.
     *
     * @param capacity maximum number of cached entries (must be {@code >= 1})
     */
    public S3FifoCache(int capacity) {
        this(capacity, DEFAULT_SMALL_RATIO);
    }

    /**
     * Creates an S3-FIFO cache with a custom small-queue ratio.
     *
     * @param capacity   maximum number of cached entries (must be {@code >= 1})
     * @param smallRatio fraction of capacity dedicated to the small queue, in {@code (0.0, 1.0)}
     */
    public S3FifoCache(int capacity, double smallRatio) {
        if (capacity < 1) {
            throw new IllegalArgumentException("capacity must be >= 1, got: " + capacity);
        }
        if (Double.isNaN(smallRatio) || smallRatio <= 0.0 || smallRatio >= 1.0) {
            throw new IllegalArgumentException("smallRatio must be in (0.0, 1.0), got: " + smallRatio);
        }
        this.capacity = capacity;
        if (capacity == 1) {
            this.smallCapacity = 0;
            this.mainCapacity = 1;
        } else {
            int computedSmall = (int) Math.round(capacity * smallRatio);
            this.smallCapacity = Math.max(1, Math.min(capacity - 1, computedSmall));
            this.mainCapacity = capacity - this.smallCapacity;
        }
        this.ghostCapacity = this.mainCapacity;
        this.map = new HashMap<>(Math.min(capacity * 2, 1024));
    }

    /**
     * Retrieves the cached value for {@code key}, incrementing its frequency counter (capped at 3) on hit.
     *
     * @param key lookup key (non-null)
     * @return {@link Optional} containing the value if present, otherwise {@link Optional#empty()}
     */
    public Optional<V> get(K key) {
        Objects.requireNonNull(key, "key must not be null");
        Node<K, V> node = map.get(key);
        if (node == null) {
            misses++;
            return Optional.empty();
        }
        hits++;
        if (node.freq < MAX_FREQ) {
            node.freq++;
        }
        return Optional.of(node.value);
    }

    /**
     * Inserts or updates a cache entry.
     * <p>
     * Existing keys are updated in-place and have their frequency incremented.
     * New keys previously evicted from the small queue (present in the ghost queue) are inserted
     * directly into the main queue; all other new keys enter the small queue.
     *
     * @param key   entry key (non-null)
     * @param value entry value (non-null)
     */
    public void put(K key, V value) {
        Objects.requireNonNull(key, "key must not be null");
        Objects.requireNonNull(value, "value must not be null");

        Node<K, V> existing = map.get(key);
        if (existing != null) {
            existing.value = value;
            if (existing.freq < MAX_FREQ) {
                existing.freq++;
            }
            return;
        }

        boolean inGhost = ghostQueue.remove(key);
        if (inGhost || smallCapacity == 0) {
            if (inGhost) {
                ghostHits++;
            }
            while (mainQueue.size() >= mainCapacity) {
                evictFromMain();
            }
            Node<K, V> node = new Node<>(key, value, QueueType.MAIN);
            mainQueue.addLast(node);
            map.put(key, node);
        } else {
            while (smallQueue.size() >= smallCapacity) {
                evictFromSmall();
            }
            Node<K, V> node = new Node<>(key, value, QueueType.SMALL);
            smallQueue.addLast(node);
            map.put(key, node);
        }
    }

    /**
     * Removes the entry associated with {@code key} if present.
     *
     * @param key key to invalidate (non-null)
     * @return {@code true} if an entry was removed, {@code false} otherwise
     */
    public boolean invalidate(K key) {
        Objects.requireNonNull(key, "key must not be null");
        Node<K, V> node = map.remove(key);
        if (node == null) {
            return false;
        }
        if (node.queueType == QueueType.SMALL) {
            smallQueue.remove(node);
        } else {
            mainQueue.remove(node);
        }
        return true;
    }

    /**
     * Checks whether {@code key} is currently cached without mutating frequency or stats.
     */
    public boolean containsKey(K key) {
        Objects.requireNonNull(key, "key must not be null");
        return map.containsKey(key);
    }

    /**
     * Clears all cached entries and ghost history. Statistics are preserved.
     */
    public void clear() {
        map.clear();
        smallQueue.clear();
        mainQueue.clear();
        ghostQueue.clear();
    }

    /**
     * Returns an immutable snapshot of cache statistics.
     */
    public S3FifoCacheStats stats() {
        return new S3FifoCacheStats(
                hits,
                misses,
                evictions,
                promotions,
                ghostHits,
                map.size(),
                smallQueue.size(),
                mainQueue.size(),
                ghostQueue.size()
        );
    }

    public int size() {
        return map.size();
    }

    public int capacity() {
        return capacity;
    }

    public int smallCapacity() {
        return smallCapacity;
    }

    public int mainCapacity() {
        return mainCapacity;
    }

    public int ghostCapacity() {
        return ghostCapacity;
    }

    private void evictFromSmall() {
        Node<K, V> candidate = smallQueue.pollFirst();
        if (candidate == null) {
            return;
        }
        if (candidate.freq > 0) {
            while (mainQueue.size() >= mainCapacity) {
                evictFromMain();
            }
            candidate.freq = 0;
            candidate.queueType = QueueType.MAIN;
            mainQueue.addLast(candidate);
            promotions++;
        } else {
            map.remove(candidate.key);
            evictions++;
            recordGhost(candidate.key);
        }
    }

    private void evictFromMain() {
        while (!mainQueue.isEmpty()) {
            Node<K, V> candidate = mainQueue.pollFirst();
            if (candidate.freq > 0) {
                candidate.freq--;
                mainQueue.addLast(candidate);
            } else {
                map.remove(candidate.key);
                evictions++;
                return;
            }
        }
    }

    private void recordGhost(K key) {
        if (ghostCapacity <= 0) {
            return;
        }
        if (ghostQueue.size() >= ghostCapacity) {
            Iterator<K> it = ghostQueue.iterator();
            if (it.hasNext()) {
                it.next();
                it.remove();
            }
        }
        ghostQueue.add(key);
    }
}

package com.msp.cache.lfu;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Strict O(1) LFU (Least Frequently Used) cache with LRU tie-breaking.
 * <p>
 * Implements the Shah-Mitra-Matani doubly-linked frequency-bucket structure:
 * <ul>
 *     <li>Outer doubly-linked list of {@code FreqBucket} nodes sorted by ascending frequency.</li>
 *     <li>Inner doubly-linked list of cache entries per frequency bucket ordered by recency (MRU at head, LRU at tail).</li>
 *     <li>HashMap from key to entry node for O(1) lookup.</li>
 * </ul>
 * Every operation ({@link #get}, {@link #put}, {@link #invalidate}, {@link #minFrequency}, {@link #frequencyOf})
 * executes in strict O(1) worst-case time (assuming O(1) hash map access).
 *
 * @param <K> cache key type (non-null)
 * @param <V> cache value type (non-null)
 */
public final class LfuCache<K, V> {

    private static final class FreqBucket<K, V> {
        final long freq;
        FreqBucket<K, V> prev;
        FreqBucket<K, V> next;
        Node<K, V> head; // most recently used
        Node<K, V> tail; // least recently used
        int size;

        FreqBucket(long freq) {
            this.freq = freq;
        }

        void addFirst(Node<K, V> node) {
            node.bucket = this;
            node.prev = null;
            node.next = head;
            if (head != null) {
                head.prev = node;
            } else {
                tail = node;
            }
            head = node;
            size++;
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
            node.bucket = null;
            size--;
        }

        Node<K, V> pollLast() {
            if (tail == null) {
                return null;
            }
            Node<K, V> victim = tail;
            remove(victim);
            return victim;
        }

        boolean isEmpty() {
            return size == 0;
        }
    }

    private static final class Node<K, V> {
        final K key;
        V value;
        FreqBucket<K, V> bucket;
        Node<K, V> prev;
        Node<K, V> next;

        Node(K key, V value) {
            this.key = key;
            this.value = value;
        }
    }

    private final int capacity;
    private final Map<K, Node<K, V>> keyMap;
    private final FreqBucket<K, V> bucketHead; // sentinel (freq = 0)
    private final FreqBucket<K, V> bucketTail; // sentinel (freq = Long.MAX_VALUE)

    private long hits;
    private long misses;
    private long evictions;

    /**
     * Creates an O(1) LFU cache with the specified maximum capacity.
     *
     * @param capacity maximum number of cached entries (must be {@code >= 1})
     */
    public LfuCache(int capacity) {
        if (capacity < 1) {
            throw new IllegalArgumentException("capacity must be >= 1, got: " + capacity);
        }
        this.capacity = capacity;
        this.keyMap = new HashMap<>(Math.min(capacity * 2, 1024));
        this.bucketHead = new FreqBucket<>(0L);
        this.bucketTail = new FreqBucket<>(Long.MAX_VALUE);
        this.bucketHead.next = this.bucketTail;
        this.bucketTail.prev = this.bucketHead;
    }

    /**
     * Retrieves the cached value for {@code key} and increments its access frequency in O(1).
     */
    public Optional<V> get(K key) {
        Objects.requireNonNull(key, "key must not be null");
        Node<K, V> node = keyMap.get(key);
        if (node == null) {
            misses++;
            return Optional.empty();
        }
        hits++;
        incrementFrequency(node);
        return Optional.of(node.value);
    }

    /**
     * Inserts or updates a cache entry in O(1).
     * <p>
     * Updating an existing key increments its frequency and moves it to MRU position in the new bucket.
     * Inserting a new key into a full cache evicts the least frequently used entry (breaking ties by LRU).
     */
    public void put(K key, V value) {
        Objects.requireNonNull(key, "key must not be null");
        Objects.requireNonNull(value, "value must not be null");

        Node<K, V> existing = keyMap.get(key);
        if (existing != null) {
            existing.value = value;
            incrementFrequency(existing);
            return;
        }

        if (keyMap.size() >= capacity) {
            evictLeastFrequentlyUsed();
        }

        FreqBucket<K, V> freqOneBucket = getOrInsertBucketAfter(bucketHead, 1L);
        Node<K, V> node = new Node<>(key, value);
        freqOneBucket.addFirst(node);
        keyMap.put(key, node);
    }

    /**
     * Removes the entry for {@code key} in strict O(1) time.
     *
     * @return the removed value, or {@link Optional#empty()} if absent
     */
    public Optional<V> invalidate(K key) {
        Objects.requireNonNull(key, "key must not be null");
        Node<K, V> node = keyMap.remove(key);
        if (node == null) {
            return Optional.empty();
        }
        FreqBucket<K, V> bucket = node.bucket;
        bucket.remove(node);
        if (bucket.isEmpty()) {
            unlinkBucket(bucket);
        }
        return Optional.of(node.value);
    }

    /**
     * Returns whether {@code key} is present without affecting frequency or statistics.
     */
    public boolean containsKey(K key) {
        Objects.requireNonNull(key, "key must not be null");
        return keyMap.containsKey(key);
    }

    /**
     * Returns the current access frequency of {@code key}, or {@code 0} if not cached.
     */
    public long frequencyOf(K key) {
        Objects.requireNonNull(key, "key must not be null");
        Node<K, V> node = keyMap.get(key);
        return node == null ? 0L : node.bucket.freq;
    }

    /**
     * Returns the lowest frequency currently present in the cache, or {@code 0} if empty.
     */
    public long minFrequency() {
        return bucketHead.next == bucketTail ? 0L : bucketHead.next.freq;
    }

    /**
     * Removes all entries from the cache. Statistics are preserved.
     */
    public void clear() {
        keyMap.clear();
        bucketHead.next = bucketTail;
        bucketTail.prev = bucketHead;
    }

    public int size() {
        return keyMap.size();
    }

    public int capacity() {
        return capacity;
    }

    public LfuCacheStats stats() {
        return new LfuCacheStats(hits, misses, evictions, keyMap.size(), minFrequency());
    }

    private void incrementFrequency(Node<K, V> node) {
        FreqBucket<K, V> current = node.bucket;
        long nextFreq = current.freq + 1;
        FreqBucket<K, V> target = getOrInsertBucketAfter(current, nextFreq);
        current.remove(node);
        target.addFirst(node);
        if (current.isEmpty()) {
            unlinkBucket(current);
        }
    }

    private void evictLeastFrequentlyUsed() {
        FreqBucket<K, V> minBucket = bucketHead.next;
        if (minBucket == bucketTail) {
            return;
        }
        Node<K, V> victim = minBucket.pollLast();
        if (victim != null) {
            keyMap.remove(victim.key);
            evictions++;
            if (minBucket.isEmpty()) {
                unlinkBucket(minBucket);
            }
        }
    }

    private FreqBucket<K, V> getOrInsertBucketAfter(FreqBucket<K, V> prevBucket, long freq) {
        FreqBucket<K, V> nextBucket = prevBucket.next;
        if (nextBucket != bucketTail && nextBucket.freq == freq) {
            return nextBucket;
        }
        FreqBucket<K, V> created = new FreqBucket<>(freq);
        created.prev = prevBucket;
        created.next = nextBucket;
        prevBucket.next = created;
        nextBucket.prev = created;
        return created;
    }

    private void unlinkBucket(FreqBucket<K, V> bucket) {
        bucket.prev.next = bucket.next;
        bucket.next.prev = bucket.prev;
        bucket.prev = null;
        bucket.next = null;
    }
}

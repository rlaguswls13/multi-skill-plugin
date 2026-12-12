package com.msp.cache.writebehind;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Coalescing Write-Behind cache in pure Java 21.
 * <p>
 * Buffers multiple updates to the same key in memory and merges them into a single batched
 * mutation when flushed via {@link #flush()}, {@link #flushIfNeeded()}, batch threshold auto-flush,
 * dirty-victim eviction protection, or {@link #close()}.
 * <p>
 * If the downstream {@code batchWriter} throws an exception during {@link #flush()}, pending dirty
 * entries are preserved for retry and {@code failedFlushes} is incremented.
 * Not thread-safe; wrap with external synchronization if shared across threads.
 *
 * @param <K> cache key type (non-null)
 * @param <V> cache value type (non-null)
 */
public final class WriteBehindCache<K, V> implements AutoCloseable {

    private final int capacity;
    private final int batchThreshold;
    private final Duration flushInterval;
    private final Clock clock;
    private final Consumer<Map<K, V>> batchWriter;

    private final LinkedHashMap<K, V> cache;
    private final LinkedHashMap<K, V> dirty;

    private Instant lastFlushTime;
    private long hits;
    private long misses;
    private long writes;
    private long coalescedWrites;
    private long evictions;
    private long flushes;
    private long flushedEntries;
    private long failedFlushes;

    public WriteBehindCache(int capacity, int batchThreshold, Consumer<Map<K, V>> batchWriter) {
        this(capacity, batchThreshold, null, Clock.systemUTC(), batchWriter);
    }

    public WriteBehindCache(
            int capacity,
            int batchThreshold,
            Duration flushInterval,
            Clock clock,
            Consumer<Map<K, V>> batchWriter
    ) {
        if (capacity < 1) {
            throw new IllegalArgumentException("capacity must be >= 1, got: " + capacity);
        }
        if (batchThreshold < 0) {
            throw new IllegalArgumentException("batchThreshold must be >= 0, got: " + batchThreshold);
        }
        if (flushInterval != null && (flushInterval.isZero() || flushInterval.isNegative())) {
            throw new IllegalArgumentException("flushInterval must be positive when provided, got: " + flushInterval);
        }
        this.capacity = capacity;
        this.batchThreshold = batchThreshold;
        this.flushInterval = flushInterval;
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
        this.batchWriter = Objects.requireNonNull(batchWriter, "batchWriter must not be null");

        this.cache = new LinkedHashMap<>(capacity + 1, 0.75f, true);
        this.dirty = new LinkedHashMap<>();
        this.lastFlushTime = clock.instant();
    }

    public Optional<V> get(K key) {
        Objects.requireNonNull(key, "key must not be null");
        V value = cache.get(key);
        if (value == null) {
            misses++;
            return Optional.empty();
        }
        hits++;
        return Optional.of(value);
    }

    public Optional<V> put(K key, V value) {
        Objects.requireNonNull(key, "key must not be null");
        Objects.requireNonNull(value, "value must not be null");

        boolean isNew = !cache.containsKey(key);
        if (isNew && cache.size() >= capacity) {
            evictLruSafely();
        }

        V prev = cache.put(key, value);
        writes++;
        if (dirty.containsKey(key)) {
            coalescedWrites++;
        }
        dirty.put(key, value);

        if (batchThreshold > 0 && dirty.size() >= batchThreshold) {
            flush();
        }
        return Optional.ofNullable(prev);
    }

    /**
     * Flushes all pending dirty entries to the downstream {@code batchWriter} in a single batch.
     *
     * @return number of unique dirty keys flushed (0 if no pending dirty entries)
     */
    public int flush() {
        if (dirty.isEmpty()) {
            return 0;
        }
        Map<K, V> batch = Collections.unmodifiableMap(new LinkedHashMap<>(dirty));
        try {
            batchWriter.accept(batch);
        } catch (RuntimeException ex) {
            failedFlushes++;
            throw ex;
        }
        int count = batch.size();
        dirty.clear();
        lastFlushTime = clock.instant();
        flushes++;
        flushedEntries += count;
        return count;
    }

    /**
     * Flushes pending dirty entries if either the batch threshold or flush interval has been reached.
     *
     * @return number of unique dirty keys flushed, or 0 if flush criteria were not met
     */
    public int flushIfNeeded() {
        if (dirty.isEmpty()) {
            return 0;
        }
        boolean thresholdReached = batchThreshold > 0 && dirty.size() >= batchThreshold;
        boolean intervalReached = flushInterval != null
                && !Duration.between(lastFlushTime, clock.instant()).minus(flushInterval).isNegative();
        if (thresholdReached || intervalReached) {
            return flush();
        }
        return 0;
    }

    public Optional<V> invalidate(K key) {
        Objects.requireNonNull(key, "key must not be null");
        dirty.remove(key);
        return Optional.ofNullable(cache.remove(key));
    }

    public boolean containsKey(K key) {
        Objects.requireNonNull(key, "key must not be null");
        return cache.containsKey(key);
    }

    public int dirtyCount() {
        return dirty.size();
    }

    public Set<K> dirtyKeys() {
        return Collections.unmodifiableSet(dirty.keySet());
    }

    public int size() {
        return cache.size();
    }

    public int capacity() {
        return capacity;
    }

    public WriteBehindStats stats() {
        return new WriteBehindStats(
                hits,
                misses,
                writes,
                coalescedWrites,
                evictions,
                flushes,
                flushedEntries,
                failedFlushes,
                cache.size(),
                dirty.size()
        );
    }

    @Override
    public void close() {
        flush();
    }

    private void evictLruSafely() {
        Iterator<K> it = cache.keySet().iterator();
        if (!it.hasNext()) {
            return;
        }
        K victim = it.next();
        if (dirty.containsKey(victim)) {
            flush();
        }
        cache.remove(victim);
        evictions++;
    }
}

package com.msp.cache.writethrough;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.LongAdder;

/**
 * Thread-safe synchronous Write-Through + coalesced Read-Through cache with TTL and LRU eviction.
 * <p>
 * Guarantees:
 * <ul>
 *     <li>{@link #put(Object, Object)} and {@link #remove(Object)} persist synchronously to the
 *     {@link WriteThroughStore} before updating the in-memory LRU cache (if the backing store fails,
 *     the cache is not mutated).</li>
 *     <li>{@link #get(Object)} performs per-key singleflight coalescing on cache misses so concurrent
 *     callers for the same key share a single backing-store {@code load(key)} invocation.</li>
 *     <li>Entries expire strictly according to the injectable {@link Clock} and are evicted in LRU
 *     order when {@code maxSize} is exceeded.</li>
 * </ul>
 *
 * @param <K> key type
 * @param <V> value type
 */
public final class WriteThroughCache<K, V> {

    private final int maxSize;
    private final Duration ttl;
    private final WriteThroughStore<K, V> store;
    private final Clock clock;

    private final Object cacheLock = new Object();
    private final LinkedHashMap<K, Entry<V>> cache;
    private final ConcurrentHashMap<K, CompletableFuture<Optional<V>>> inFlightLoads = new ConcurrentHashMap<>();

    private final LongAdder hits = new LongAdder();
    private final LongAdder misses = new LongAdder();
    private final LongAdder loads = new LongAdder();
    private final LongAdder coalescedLoads = new LongAdder();
    private final LongAdder writes = new LongAdder();
    private final LongAdder deletes = new LongAdder();
    private final LongAdder evictions = new LongAdder();
    private final LongAdder expirations = new LongAdder();

    public WriteThroughCache(int maxSize, Duration ttl, WriteThroughStore<K, V> store) {
        this(maxSize, ttl, store, Clock.systemUTC());
    }

    public WriteThroughCache(int maxSize, Duration ttl, WriteThroughStore<K, V> store, Clock clock) {
        if (maxSize <= 0) {
            throw new IllegalArgumentException("maxSize must be positive: " + maxSize);
        }
        Objects.requireNonNull(ttl, "ttl must not be null");
        if (ttl.isNegative() || ttl.isZero()) {
            throw new IllegalArgumentException("ttl must be positive: " + ttl);
        }
        this.maxSize = maxSize;
        this.ttl = ttl;
        this.store = Objects.requireNonNull(store, "store must not be null");
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
        this.cache = new LinkedHashMap<>(Math.min(maxSize, 64), 0.75f, true);
    }

    /**
     * Returns the cached value if present and unexpired; otherwise loads from the backing store
     * with per-key singleflight coalescing and caches the loaded value.
     */
    public Optional<V> get(K key) {
        Objects.requireNonNull(key, "key must not be null");
        Optional<V> cached = lookupValid(key);
        if (cached != null) {
            hits.increment();
            return cached;
        }
        misses.increment();
        return loadCoalesced(key);
    }

    /**
     * Checks the local cache only without invoking the backing store.
     */
    public Optional<V> getIfPresent(K key) {
        Objects.requireNonNull(key, "key must not be null");
        Optional<V> cached = lookupValid(key);
        return cached == null ? Optional.empty() : cached;
    }

    /**
     * Synchronously writes to the backing store first, then updates the local cache.
     */
    public void put(K key, V value) {
        Objects.requireNonNull(key, "key must not be null");
        Objects.requireNonNull(value, "value must not be null");
        store.write(key, value);
        writes.increment();
        putLocal(key, value, clock.instant());
    }

    /**
     * Synchronously deletes from the backing store first, then removes from the local cache.
     */
    public void remove(K key) {
        Objects.requireNonNull(key, "key must not be null");
        store.delete(key);
        deletes.increment();
        synchronized (cacheLock) {
            cache.remove(key);
        }
    }

    /**
     * Evicts a key from the local cache without deleting it from the backing store.
     */
    public void invalidateLocal(K key) {
        Objects.requireNonNull(key, "key must not be null");
        synchronized (cacheLock) {
            cache.remove(key);
        }
    }

    /**
     * Clears all entries from the local cache without modifying the backing store.
     */
    public void clearLocal() {
        synchronized (cacheLock) {
            cache.clear();
        }
    }

    /**
     * Returns the current number of entries held in the local cache.
     */
    public int size() {
        synchronized (cacheLock) {
            return cache.size();
        }
    }

    public int maxSize() {
        return maxSize;
    }

    public Duration ttl() {
        return ttl;
    }

    public WriteThroughStats stats() {
        return new WriteThroughStats(
                hits.sum(),
                misses.sum(),
                loads.sum(),
                coalescedLoads.sum(),
                writes.sum(),
                deletes.sum(),
                evictions.sum(),
                expirations.sum()
        );
    }

    private Optional<V> lookupValid(K key) {
        Instant now = clock.instant();
        synchronized (cacheLock) {
            Entry<V> entry = cache.get(key);
            if (entry == null) {
                return null;
            }
            if (!now.isBefore(entry.expiresAt)) {
                cache.remove(key);
                expirations.increment();
                return null;
            }
            return Optional.of(entry.value);
        }
    }

    private Optional<V> loadCoalesced(K key) {
        CompletableFuture<Optional<V>> newFuture = new CompletableFuture<>();
        CompletableFuture<Optional<V>> existing = inFlightLoads.putIfAbsent(key, newFuture);
        if (existing != null) {
            coalescedLoads.increment();
            return joinUnwrapped(existing);
        }

        try {
            loads.increment();
            Optional<V> loaded = Objects.requireNonNull(store.load(key), "store.load returned null Optional");
            if (loaded.isPresent()) {
                putLocal(key, loaded.get(), clock.instant());
            }
            newFuture.complete(loaded);
            return loaded;
        } catch (Throwable t) {
            newFuture.completeExceptionally(t);
            if (t instanceof RuntimeException re) {
                throw re;
            }
            if (t instanceof Error err) {
                throw err;
            }
            throw new IllegalStateException("Unexpected checked exception from WriteThroughStore", t);
        } finally {
            inFlightLoads.remove(key, newFuture);
        }
    }

    private void putLocal(K key, V value, Instant now) {
        Instant expiresAt = now.plus(ttl);
        synchronized (cacheLock) {
            cache.put(key, new Entry<>(value, expiresAt));
            while (cache.size() > maxSize) {
                Iterator<Map.Entry<K, Entry<V>>> it = cache.entrySet().iterator();
                if (it.hasNext()) {
                    it.next();
                    it.remove();
                    evictions.increment();
                }
            }
        }
    }

    private static <T> T joinUnwrapped(CompletableFuture<T> future) {
        try {
            return future.join();
        } catch (CompletionException ce) {
            Throwable cause = ce.getCause();
            if (cause instanceof RuntimeException re) {
                throw re;
            }
            if (cause instanceof Error err) {
                throw err;
            }
            throw ce;
        }
    }

    private record Entry<V>(V value, Instant expiresAt) {
    }
}

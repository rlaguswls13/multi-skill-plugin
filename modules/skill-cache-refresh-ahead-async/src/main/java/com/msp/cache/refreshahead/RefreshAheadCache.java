package com.msp.cache.refreshahead;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.LongAdder;
import java.util.function.Function;

/**
 * Asynchronous Refresh-Ahead cache that serves cached entries immediately with zero blocking
 * while proactively refreshing keys in the background once they enter the pre-expiry refresh window.
 * <p>
 * Timeline for an entry loaded at {@code t0}:
 * <ul>
 *     <li>{@code [t0, t0 + ttl - refreshAheadWindow)}: Fresh hit — served directly, no refresh.</li>
 *     <li>{@code [t0 + ttl - refreshAheadWindow, t0 + ttl)}: Refresh-ahead hit — cached value is returned
 *     immediately and a single deduplicated async refresh is dispatched on {@link Executor}.</li>
 *     <li>{@code >= t0 + ttl}: Expired — synchronous coalesced load from {@code loader}.</li>
 * </ul>
 *
 * @param <K> key type
 * @param <V> value type
 */
public final class RefreshAheadCache<K, V> implements AutoCloseable {

    private static final AtomicInteger THREAD_SEQ = new AtomicInteger(1);

    private final int maxSize;
    private final Duration ttl;
    private final Duration refreshAheadWindow;
    private final Function<K, V> loader;
    private final Executor executor;
    private final boolean ownsExecutor;
    private final Clock clock;

    private final Object cacheLock = new Object();
    private final LinkedHashMap<K, Entry<V>> cache;
    private final Set<K> refreshingKeys = ConcurrentHashMap.newKeySet();
    private final ConcurrentHashMap<K, CompletableFuture<Optional<V>>> inFlightMissLoads = new ConcurrentHashMap<>();
    private final AtomicBoolean closed = new AtomicBoolean(false);

    private final LongAdder hits = new LongAdder();
    private final LongAdder misses = new LongAdder();
    private final LongAdder refreshTriggers = new LongAdder();
    private final LongAdder refreshSuccesses = new LongAdder();
    private final LongAdder refreshFailures = new LongAdder();
    private final LongAdder deduplicatedRefreshes = new LongAdder();
    private final LongAdder evictions = new LongAdder();

    public RefreshAheadCache(
            int maxSize,
            Duration ttl,
            Duration refreshAheadWindow,
            Function<K, V> loader
    ) {
        this(maxSize, ttl, refreshAheadWindow, loader, defaultDaemonExecutor(), true, Clock.systemUTC());
    }

    public RefreshAheadCache(
            int maxSize,
            Duration ttl,
            Duration refreshAheadWindow,
            Function<K, V> loader,
            Executor executor,
            Clock clock
    ) {
        this(maxSize, ttl, refreshAheadWindow, loader, executor, false, clock);
    }

    private RefreshAheadCache(
            int maxSize,
            Duration ttl,
            Duration refreshAheadWindow,
            Function<K, V> loader,
            Executor executor,
            boolean ownsExecutor,
            Clock clock
    ) {
        if (maxSize <= 0) {
            throw new IllegalArgumentException("maxSize must be positive: " + maxSize);
        }
        Objects.requireNonNull(ttl, "ttl must not be null");
        Objects.requireNonNull(refreshAheadWindow, "refreshAheadWindow must not be null");
        if (ttl.isNegative() || ttl.isZero()) {
            throw new IllegalArgumentException("ttl must be positive: " + ttl);
        }
        if (refreshAheadWindow.isNegative() || refreshAheadWindow.isZero()) {
            throw new IllegalArgumentException("refreshAheadWindow must be positive: " + refreshAheadWindow);
        }
        if (refreshAheadWindow.compareTo(ttl) >= 0) {
            throw new IllegalArgumentException(
                    "refreshAheadWindow (" + refreshAheadWindow + ") must be strictly less than ttl (" + ttl + ")");
        }
        this.maxSize = maxSize;
        this.ttl = ttl;
        this.refreshAheadWindow = refreshAheadWindow;
        this.loader = Objects.requireNonNull(loader, "loader must not be null");
        this.executor = Objects.requireNonNull(executor, "executor must not be null");
        this.ownsExecutor = ownsExecutor;
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
        this.cache = new LinkedHashMap<>(Math.min(maxSize, 64), 0.75f, true);
    }

    /**
     * Retrieves the value for {@code key}. If unexpired and inside the refresh-ahead window,
     * returns the current cached value immediately and triggers a deduplicated background refresh.
     */
    public Optional<V> get(K key) {
        Objects.requireNonNull(key, "key must not be null");
        Instant now = clock.instant();
        Entry<V> hit = null;
        boolean triggerRefresh = false;

        synchronized (cacheLock) {
            Entry<V> entry = cache.get(key);
            if (entry != null) {
                if (now.isBefore(entry.expiresAt)) {
                    hit = entry;
                    triggerRefresh = !now.isBefore(entry.refreshAt);
                } else {
                    cache.remove(key);
                }
            }
        }

        if (hit != null) {
            hits.increment();
            if (triggerRefresh && !closed.get()) {
                triggerAsyncRefresh(key);
            }
            return Optional.of(hit.value);
        }

        misses.increment();
        return loadSynchronouslyCoalesced(key);
    }

    /**
     * Inserts or replaces a value directly with a fresh TTL.
     */
    public void put(K key, V value) {
        Objects.requireNonNull(key, "key must not be null");
        Objects.requireNonNull(value, "value must not be null");
        putLocal(key, value, clock.instant());
    }

    /**
     * Removes a key from the cache.
     */
    public void invalidate(K key) {
        Objects.requireNonNull(key, "key must not be null");
        synchronized (cacheLock) {
            cache.remove(key);
        }
    }

    /**
     * Returns whether an asynchronous refresh is currently in flight for {@code key}.
     */
    public boolean isRefreshing(K key) {
        Objects.requireNonNull(key, "key must not be null");
        return refreshingKeys.contains(key);
    }

    public int size() {
        synchronized (cacheLock) {
            return cache.size();
        }
    }

    public RefreshAheadStats stats() {
        return new RefreshAheadStats(
                hits.sum(),
                misses.sum(),
                refreshTriggers.sum(),
                refreshSuccesses.sum(),
                refreshFailures.sum(),
                deduplicatedRefreshes.sum(),
                evictions.sum()
        );
    }

    @Override
    public void close() {
        if (closed.compareAndSet(false, true) && ownsExecutor && executor instanceof ExecutorService es) {
            es.shutdownNow();
        }
    }

    private void triggerAsyncRefresh(K key) {
        if (!refreshingKeys.add(key)) {
            deduplicatedRefreshes.increment();
            return;
        }
        refreshTriggers.increment();
        try {
            executor.execute(() -> {
                try {
                    V reloaded = loader.apply(key);
                    if (reloaded != null) {
                        putLocal(key, reloaded, clock.instant());
                    } else {
                        invalidate(key);
                    }
                    refreshSuccesses.increment();
                } catch (Throwable ignored) {
                    refreshFailures.increment();
                } finally {
                    refreshingKeys.remove(key);
                }
            });
        } catch (RuntimeException submitFailed) {
            refreshingKeys.remove(key);
            refreshFailures.increment();
        }
    }

    private Optional<V> loadSynchronouslyCoalesced(K key) {
        CompletableFuture<Optional<V>> myFuture = new CompletableFuture<>();
        CompletableFuture<Optional<V>> existing = inFlightMissLoads.putIfAbsent(key, myFuture);
        if (existing != null) {
            return joinUnwrapped(existing);
        }
        try {
            V loaded = loader.apply(key);
            Optional<V> result = Optional.ofNullable(loaded);
            if (loaded != null) {
                putLocal(key, loaded, clock.instant());
            }
            myFuture.complete(result);
            return result;
        } catch (Throwable t) {
            myFuture.completeExceptionally(t);
            if (t instanceof RuntimeException re) {
                throw re;
            }
            if (t instanceof Error err) {
                throw err;
            }
            throw new IllegalStateException("Unexpected error in loader", t);
        } finally {
            inFlightMissLoads.remove(key, myFuture);
        }
    }

    private void putLocal(K key, V value, Instant now) {
        Instant expiresAt = now.plus(ttl);
        Instant refreshAt = expiresAt.minus(refreshAheadWindow);
        synchronized (cacheLock) {
            cache.put(key, new Entry<>(value, refreshAt, expiresAt));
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

    private static ExecutorService defaultDaemonExecutor() {
        return Executors.newCachedThreadPool(r -> {
            Thread t = new Thread(r, "msp-refresh-ahead-" + THREAD_SEQ.getAndIncrement());
            t.setDaemon(true);
            return t;
        });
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

    private record Entry<V>(V value, Instant refreshAt, Instant expiresAt) {
    }
}

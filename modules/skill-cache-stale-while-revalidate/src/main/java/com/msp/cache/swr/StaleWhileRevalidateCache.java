package com.msp.cache.swr;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.LongAdder;
import java.util.function.Function;

/**
 * RFC 5861 style Stale-While-Revalidate ({@code stale-while-revalidate}) and Stale-If-Error
 * ({@code stale-if-error}) cache.
 * <p>
 * For an entry loaded at {@code t0}:
 * <ul>
 *     <li>{@code [t0, t0 + freshTtl)}: {@link SwrState#FRESH} — served immediately without hitting origin.</li>
 *     <li>{@code [t0 + freshTtl, t0 + freshTtl + staleWhileRevalidate)}: {@link SwrState#STALE_REVALIDATING} —
 *     stale value is returned immediately while a single deduplicated async revalidation runs on {@link Executor}.</li>
 *     <li>Past {@code staleWhileRevalidate}: synchronous reload from {@code originLoader} ({@link SwrState#LOADED}).
 *     If {@code originLoader} throws and {@code now < t0 + freshTtl + staleIfError}, the stale entry is served
 *     resiliently with {@link SwrState#STALE_ON_ERROR}.</li>
 * </ul>
 *
 * @param <K> key type
 * @param <V> value type
 */
public final class StaleWhileRevalidateCache<K, V> implements AutoCloseable {

    private static final AtomicInteger THREAD_SEQ = new AtomicInteger(1);

    private final int maxSize;
    private final Duration freshTtl;
    private final Duration staleWhileRevalidate;
    private final Duration staleIfError;
    private final Function<K, V> originLoader;
    private final Executor executor;
    private final boolean ownsExecutor;
    private final Clock clock;

    private final Object cacheLock = new Object();
    private final LinkedHashMap<K, Entry<V>> cache;
    private final Set<K> revalidatingKeys = ConcurrentHashMap.newKeySet();
    private final AtomicBoolean closed = new AtomicBoolean(false);

    private final LongAdder freshHits = new LongAdder();
    private final LongAdder staleWhileRevalidateHits = new LongAdder();
    private final LongAdder staleOnErrorHits = new LongAdder();
    private final LongAdder originLoads = new LongAdder();
    private final LongAdder asyncRevalidations = new LongAdder();
    private final LongAdder revalidationFailures = new LongAdder();
    private final LongAdder deduplicatedRevalidations = new LongAdder();
    private final LongAdder evictions = new LongAdder();

    public StaleWhileRevalidateCache(
            int maxSize,
            Duration freshTtl,
            Duration staleWhileRevalidate,
            Duration staleIfError,
            Function<K, V> originLoader
    ) {
        this(maxSize, freshTtl, staleWhileRevalidate, staleIfError, originLoader,
                defaultDaemonExecutor(), true, Clock.systemUTC());
    }

    public StaleWhileRevalidateCache(
            int maxSize,
            Duration freshTtl,
            Duration staleWhileRevalidate,
            Duration staleIfError,
            Function<K, V> originLoader,
            Executor executor,
            Clock clock
    ) {
        this(maxSize, freshTtl, staleWhileRevalidate, staleIfError, originLoader, executor, false, clock);
    }

    private StaleWhileRevalidateCache(
            int maxSize,
            Duration freshTtl,
            Duration staleWhileRevalidate,
            Duration staleIfError,
            Function<K, V> originLoader,
            Executor executor,
            boolean ownsExecutor,
            Clock clock
    ) {
        if (maxSize <= 0) {
            throw new IllegalArgumentException("maxSize must be positive: " + maxSize);
        }
        Objects.requireNonNull(freshTtl, "freshTtl must not be null");
        Objects.requireNonNull(staleWhileRevalidate, "staleWhileRevalidate must not be null");
        Objects.requireNonNull(staleIfError, "staleIfError must not be null");
        if (freshTtl.isNegative() || freshTtl.isZero()) {
            throw new IllegalArgumentException("freshTtl must be positive: " + freshTtl);
        }
        if (staleWhileRevalidate.isNegative()) {
            throw new IllegalArgumentException("staleWhileRevalidate must be non-negative: " + staleWhileRevalidate);
        }
        if (staleIfError.isNegative()) {
            throw new IllegalArgumentException("staleIfError must be non-negative: " + staleIfError);
        }
        this.maxSize = maxSize;
        this.freshTtl = freshTtl;
        this.staleWhileRevalidate = staleWhileRevalidate;
        this.staleIfError = staleIfError;
        this.originLoader = Objects.requireNonNull(originLoader, "originLoader must not be null");
        this.executor = Objects.requireNonNull(executor, "executor must not be null");
        this.ownsExecutor = ownsExecutor;
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
        this.cache = new LinkedHashMap<>(Math.min(maxSize, 64), 0.75f, true);
    }

    /**
     * Convenience lookup returning only the resolved value.
     */
    public V get(K key) {
        return getWithState(key).value();
    }

    /**
     * Resolves {@code key} according to RFC 5861 freshness, SWR, and SIE windows.
     */
    public SwrLookupResult<V> getWithState(K key) {
        Objects.requireNonNull(key, "key must not be null");
        Instant now = clock.instant();
        Entry<V> entry;
        synchronized (cacheLock) {
            entry = cache.get(key);
        }

        if (entry != null) {
            if (now.isBefore(entry.freshUntil)) {
                freshHits.increment();
                return new SwrLookupResult<>(entry.value, SwrState.FRESH);
            }
            if (now.isBefore(entry.swrUntil)) {
                staleWhileRevalidateHits.increment();
                if (!closed.get()) {
                    triggerAsyncRevalidation(key);
                }
                return new SwrLookupResult<>(entry.value, SwrState.STALE_REVALIDATING);
            }
        }

        // Cache miss or beyond SWR window -> attempt synchronous origin load
        originLoads.increment();
        try {
            V freshValue = Objects.requireNonNull(originLoader.apply(key), "originLoader returned null");
            putLocal(key, freshValue, clock.instant());
            return new SwrLookupResult<>(freshValue, SwrState.LOADED);
        } catch (RuntimeException originFailure) {
            if (entry != null && now.isBefore(entry.sieUntil)) {
                staleOnErrorHits.increment();
                return new SwrLookupResult<>(entry.value, SwrState.STALE_ON_ERROR);
            }
            if (entry != null && !now.isBefore(entry.maxRetentionUntil())) {
                synchronized (cacheLock) {
                    cache.remove(key, entry);
                }
            }
            throw originFailure;
        }
    }

    /**
     * Explicitly seeds or updates a fresh entry in the cache.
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

    public boolean isRevalidating(K key) {
        Objects.requireNonNull(key, "key must not be null");
        return revalidatingKeys.contains(key);
    }

    public int size() {
        synchronized (cacheLock) {
            return cache.size();
        }
    }

    public SwrStats stats() {
        return new SwrStats(
                freshHits.sum(),
                staleWhileRevalidateHits.sum(),
                staleOnErrorHits.sum(),
                originLoads.sum(),
                asyncRevalidations.sum(),
                revalidationFailures.sum(),
                deduplicatedRevalidations.sum(),
                evictions.sum()
        );
    }

    @Override
    public void close() {
        if (closed.compareAndSet(false, true) && ownsExecutor && executor instanceof ExecutorService es) {
            es.shutdownNow();
        }
    }

    private void triggerAsyncRevalidation(K key) {
        if (!revalidatingKeys.add(key)) {
            deduplicatedRevalidations.increment();
            return;
        }
        asyncRevalidations.increment();
        try {
            executor.execute(() -> {
                try {
                    V reloaded = originLoader.apply(key);
                    if (reloaded != null) {
                        putLocal(key, reloaded, clock.instant());
                    } else {
                        revalidationFailures.increment();
                    }
                } catch (Throwable ignored) {
                    revalidationFailures.increment();
                } finally {
                    revalidatingKeys.remove(key);
                }
            });
        } catch (RuntimeException submitFailed) {
            revalidatingKeys.remove(key);
            revalidationFailures.increment();
        }
    }

    private void putLocal(K key, V value, Instant now) {
        Instant freshUntil = now.plus(freshTtl);
        Instant swrUntil = freshUntil.plus(staleWhileRevalidate);
        Instant sieUntil = freshUntil.plus(staleIfError);
        synchronized (cacheLock) {
            cache.put(key, new Entry<>(value, freshUntil, swrUntil, sieUntil));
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
            Thread t = new Thread(r, "msp-swr-revalidate-" + THREAD_SEQ.getAndIncrement());
            t.setDaemon(true);
            return t;
        });
    }

    private record Entry<V>(V value, Instant freshUntil, Instant swrUntil, Instant sieUntil) {
        Instant maxRetentionUntil() {
            return swrUntil.isAfter(sieUntil) ? swrUntil : sieUntil;
        }
    }
}

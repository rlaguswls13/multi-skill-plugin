package com.msp.msg.querybus;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Iterator;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.LongAdder;

/**
 * Thread-safe typed CQRS Query Bus with optional per-query-type TTL result caching,
 * injectable {@link Clock}, selective cache invalidation, and hit/miss statistics.
 */
public final class CacheableQueryBus {

    private record RegisteredHandler(QueryHandler<?, ?> handler, Duration ttl) {}
    private record CacheKey(Class<?> queryType, Query<?> query) {}
    private record CacheEntry(Object value, Instant expiresAt) {}

    private final Clock clock;
    private final ConcurrentHashMap<Class<?>, RegisteredHandler> handlers = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<CacheKey, CacheEntry> cache = new ConcurrentHashMap<>();

    private final LongAdder hits = new LongAdder();
    private final LongAdder misses = new LongAdder();
    private final LongAdder evictions = new LongAdder();
    private final LongAdder invalidations = new LongAdder();

    public CacheableQueryBus() {
        this(Clock.systemUTC());
    }

    public CacheableQueryBus(Clock clock) {
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
    }

    /**
     * Registers a query handler without caching.
     */
    public <Q extends Query<R>, R> CacheableQueryBus register(Class<Q> queryType, QueryHandler<Q, R> handler) {
        Objects.requireNonNull(queryType, "queryType must not be null");
        Objects.requireNonNull(handler, "handler must not be null");
        if (handlers.putIfAbsent(queryType, new RegisteredHandler(handler, null)) != null) {
            throw new IllegalStateException("QueryHandler already registered for: " + queryType.getName());
        }
        return this;
    }

    /**
     * Registers a query handler with per-query-type TTL caching.
     */
    public <Q extends Query<R>, R> CacheableQueryBus register(
            Class<Q> queryType,
            QueryHandler<Q, R> handler,
            Duration ttl
    ) {
        Objects.requireNonNull(queryType, "queryType must not be null");
        Objects.requireNonNull(handler, "handler must not be null");
        Objects.requireNonNull(ttl, "ttl must not be null");
        if (ttl.isZero() || ttl.isNegative()) {
            throw new IllegalArgumentException("ttl must be positive");
        }
        if (handlers.putIfAbsent(queryType, new RegisteredHandler(handler, ttl)) != null) {
            throw new IllegalStateException("QueryHandler already registered for: " + queryType.getName());
        }
        return this;
    }

    /**
     * Executes {@code query}, returning a cached result if TTL caching is configured for
     * {@code query.getClass()} and a non-expired entry exists.
     */
    @SuppressWarnings("unchecked")
    public <Q extends Query<R>, R> R ask(Q query) {
        Objects.requireNonNull(query, "query must not be null");
        RegisteredHandler registered = handlers.get(query.getClass());
        if (registered == null) {
            throw new QueryHandlerNotFoundException(query.getClass());
        }

        QueryHandler<Q, R> handler = (QueryHandler<Q, R>) registered.handler();
        Duration ttl = registered.ttl();
        if (ttl == null) {
            return handler.handle(query);
        }

        CacheKey key = new CacheKey(query.getClass(), query);
        Instant now = clock.instant();
        CacheEntry existing = cache.get(key);
        if (existing != null) {
            if (now.isBefore(existing.expiresAt())) {
                hits.increment();
                return (R) existing.value();
            }
            if (cache.remove(key, existing)) {
                evictions.increment();
            }
        }

        misses.increment();
        R result = handler.handle(query);
        if (result != null) {
            cache.put(key, new CacheEntry(result, now.plus(ttl)));
        }
        return result;
    }

    /**
     * Alias for {@link #ask(Query)}.
     */
    public <Q extends Query<R>, R> R dispatch(Q query) {
        return ask(query);
    }

    /**
     * Invalidates the cached result for a single query instance, if present.
     */
    public boolean invalidate(Query<?> query) {
        Objects.requireNonNull(query, "query must not be null");
        CacheKey key = new CacheKey(query.getClass(), query);
        if (cache.remove(key) != null) {
            invalidations.increment();
            return true;
        }
        return false;
    }

    /**
     * Invalidates all cached entries for {@code queryType} and returns the count removed.
     */
    public int invalidateType(Class<? extends Query<?>> queryType) {
        Objects.requireNonNull(queryType, "queryType must not be null");
        int removed = 0;
        Iterator<Map.Entry<CacheKey, CacheEntry>> it = cache.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<CacheKey, CacheEntry> entry = it.next();
            if (entry.getKey().queryType().equals(queryType)) {
                if (cache.remove(entry.getKey(), entry.getValue())) {
                    removed++;
                    invalidations.increment();
                }
            }
        }
        return removed;
    }

    /**
     * Invalidates all cached entries across all query types and returns the count removed.
     */
    public int invalidateAll() {
        int removed = 0;
        Iterator<Map.Entry<CacheKey, CacheEntry>> it = cache.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<CacheKey, CacheEntry> entry = it.next();
            if (cache.remove(entry.getKey(), entry.getValue())) {
                removed++;
                invalidations.increment();
            }
        }
        return removed;
    }

    /**
     * Evicts all expired cache entries as of {@code clock.instant()} and returns the count evicted.
     */
    public int evictExpired() {
        Instant now = clock.instant();
        int evicted = 0;
        Iterator<Map.Entry<CacheKey, CacheEntry>> it = cache.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<CacheKey, CacheEntry> entry = it.next();
            if (!now.isBefore(entry.getValue().expiresAt())) {
                if (cache.remove(entry.getKey(), entry.getValue())) {
                    evicted++;
                    evictions.increment();
                }
            }
        }
        return evicted;
    }

    public QueryCacheStats stats() {
        return new QueryCacheStats(
                hits.sum(),
                misses.sum(),
                evictions.sum(),
                invalidations.sum(),
                cache.size()
        );
    }
}

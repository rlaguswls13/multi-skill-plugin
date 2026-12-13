package com.msp.cache.negative;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.atomic.LongAdder;
import java.util.function.Function;

/**
 * Cache penetration defense cache that stores absent/null lookup results using an internal
 * {@code NULL_SENTINEL} with a dedicated (typically shorter) {@code negativeTtl} distinct from
 * {@code positiveTtl}.
 * <p>
 * Repeated queries for non-existent keys (e.g., invalid IDs or scraping attacks) hit the negative
 * sentinel in memory instead of penetrating to the database, while explicit {@link #invalidate(Object)}
 * or {@link #put(Object, Object)} immediately clears the negative sentinel when data is created.
 *
 * @param <K> key type
 * @param <V> value type
 */
public final class NegativeSentinelCache<K, V> {

    private static final Object NULL_SENTINEL = new Object();

    private final int maxSize;
    private final Duration positiveTtl;
    private final Duration negativeTtl;
    private final Clock clock;

    private final Object cacheLock = new Object();
    private final LinkedHashMap<K, Entry> cache;

    private final LongAdder positiveHits = new LongAdder();
    private final LongAdder negativeHits = new LongAdder();
    private final LongAdder misses = new LongAdder();
    private final LongAdder originPositiveLoads = new LongAdder();
    private final LongAdder originNegativeLoads = new LongAdder();
    private final LongAdder evictions = new LongAdder();
    private final LongAdder expirations = new LongAdder();

    public NegativeSentinelCache(int maxSize, Duration positiveTtl, Duration negativeTtl) {
        this(maxSize, positiveTtl, negativeTtl, Clock.systemUTC());
    }

    public NegativeSentinelCache(int maxSize, Duration positiveTtl, Duration negativeTtl, Clock clock) {
        if (maxSize <= 0) {
            throw new IllegalArgumentException("maxSize must be positive: " + maxSize);
        }
        Objects.requireNonNull(positiveTtl, "positiveTtl must not be null");
        Objects.requireNonNull(negativeTtl, "negativeTtl must not be null");
        if (positiveTtl.isNegative() || positiveTtl.isZero()) {
            throw new IllegalArgumentException("positiveTtl must be positive: " + positiveTtl);
        }
        if (negativeTtl.isNegative() || negativeTtl.isZero()) {
            throw new IllegalArgumentException("negativeTtl must be positive: " + negativeTtl);
        }
        this.maxSize = maxSize;
        this.positiveTtl = positiveTtl;
        this.negativeTtl = negativeTtl;
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
        this.cache = new LinkedHashMap<>(Math.min(maxSize, 64), 0.75f, true);
    }

    /**
     * Looks up {@code key}, returning cached positive value or cached negative {@link Optional#empty()}
     * without hitting {@code loader}. On miss or expiry, invokes {@code loader} and caches either the
     * present value (for {@code positiveTtl}) or the internal null sentinel (for {@code negativeTtl}).
     */
    @SuppressWarnings("unchecked")
    public Optional<V> get(K key, Function<K, Optional<V>> loader) {
        Objects.requireNonNull(key, "key must not be null");
        Objects.requireNonNull(loader, "loader must not be null");

        Instant now = clock.instant();
        synchronized (cacheLock) {
            Entry entry = cache.get(key);
            if (entry != null) {
                if (!now.isBefore(entry.expiresAt)) {
                    cache.remove(key);
                    expirations.increment();
                } else if (entry.rawValue == NULL_SENTINEL) {
                    negativeHits.increment();
                    return Optional.empty();
                } else {
                    positiveHits.increment();
                    return Optional.of((V) entry.rawValue);
                }
            }
        }

        misses.increment();
        Optional<V> loaded = Objects.requireNonNull(loader.apply(key), "loader returned null Optional");
        Instant loadedAt = clock.instant();
        if (loaded.isPresent()) {
            originPositiveLoads.increment();
            putEntry(key, loaded.get(), loadedAt.plus(positiveTtl));
        } else {
            originNegativeLoads.increment();
            putEntry(key, NULL_SENTINEL, loadedAt.plus(negativeTtl));
        }
        return loaded;
    }

    /**
     * Convenience overload for loaders that return {@code null} to signify absence.
     */
    public Optional<V> getNullable(K key, Function<K, V> nullableLoader) {
        Objects.requireNonNull(nullableLoader, "nullableLoader must not be null");
        return get(key, k -> Optional.ofNullable(nullableLoader.apply(k)));
    }

    /**
     * Stores a positive value with {@code positiveTtl}, overwriting any existing negative sentinel.
     */
    public void put(K key, V value) {
        Objects.requireNonNull(key, "key must not be null");
        Objects.requireNonNull(value, "value must not be null");
        putEntry(key, value, clock.instant().plus(positiveTtl));
    }

    /**
     * Explicitly caches a negative sentinel for {@code key} using {@code negativeTtl}.
     */
    public void putNegative(K key) {
        Objects.requireNonNull(key, "key must not be null");
        putEntry(key, NULL_SENTINEL, clock.instant().plus(negativeTtl));
    }

    /**
     * Returns {@code true} if {@code key} is currently cached as a non-expired negative sentinel.
     */
    public boolean isNegativelyCached(K key) {
        Objects.requireNonNull(key, "key must not be null");
        Instant now = clock.instant();
        synchronized (cacheLock) {
            Entry entry = cache.get(key);
            if (entry == null) {
                return false;
            }
            if (!now.isBefore(entry.expiresAt)) {
                cache.remove(key);
                expirations.increment();
                return false;
            }
            return entry.rawValue == NULL_SENTINEL;
        }
    }

    /**
     * Explicitly removes either a positive entry or a negative sentinel for {@code key}.
     */
    public void invalidate(K key) {
        Objects.requireNonNull(key, "key must not be null");
        synchronized (cacheLock) {
            cache.remove(key);
        }
    }

    public void clear() {
        synchronized (cacheLock) {
            cache.clear();
        }
    }

    public int size() {
        synchronized (cacheLock) {
            return cache.size();
        }
    }

    public Duration positiveTtl() {
        return positiveTtl;
    }

    public Duration negativeTtl() {
        return negativeTtl;
    }

    public NegativeCacheStats stats() {
        return new NegativeCacheStats(
                positiveHits.sum(),
                negativeHits.sum(),
                misses.sum(),
                originPositiveLoads.sum(),
                originNegativeLoads.sum(),
                evictions.sum(),
                expirations.sum()
        );
    }

    private void putEntry(K key, Object rawValue, Instant expiresAt) {
        synchronized (cacheLock) {
            cache.put(key, new Entry(rawValue, expiresAt));
            while (cache.size() > maxSize) {
                Iterator<Map.Entry<K, Entry>> it = cache.entrySet().iterator();
                if (it.hasNext()) {
                    it.next();
                    it.remove();
                    evictions.increment();
                }
            }
        }
    }

    private record Entry(Object rawValue, Instant expiresAt) {
    }
}

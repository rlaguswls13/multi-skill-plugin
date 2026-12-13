package com.msp.cache.xfetch;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.LongAdder;
import java.util.function.DoubleSupplier;
import java.util.function.Function;

/**
 * Cache stampede preventer implementing Vattani et al. (VLDB 2015) XFetch optimal probabilistic
 * early expiration.
 * <p>
 * On each cache hit before hard expiry, the entry is probabilistically recomputed early when:
 * <pre>
 *     now - delta * beta * ln(rand) &gt;= expiry
 * </pre>
 * where:
 * <ul>
 *     <li>{@code delta} is the measured recomputation duration for that key,</li>
 *     <li>{@code beta > 0} tunes aggressiveness (default {@code 1.0}; higher values refresh earlier),</li>
 *     <li>{@code rand} is uniformly sampled in {@code (0, 1]} via injectable {@link DoubleSupplier}.</li>
 * </ul>
 * Because {@code ln(rand) <= 0}, the term {@code -delta * beta * ln(rand)} is non-negative and grows
 * exponentially unlikely to trigger far from expiry while guaranteeing smooth early refresh as
 * {@code now} approaches {@code expiry} — preventing thundering-herd cache stampedes without locks.
 *
 * @param <K> key type
 * @param <V> value type
 */
public final class XFetchCache<K, V> {

    private final int maxSize;
    private final Duration ttl;
    private final double beta;
    private final Clock clock;
    private final DoubleSupplier randomSupplier;

    private final Object cacheLock = new Object();
    private final LinkedHashMap<K, Entry<V>> cache;

    private final LongAdder hits = new LongAdder();
    private final LongAdder misses = new LongAdder();
    private final LongAdder earlyRecomputations = new LongAdder();
    private final LongAdder expiredRecomputations = new LongAdder();
    private final LongAdder evictions = new LongAdder();

    public XFetchCache(int maxSize, Duration ttl) {
        this(maxSize, ttl, 1.0, Clock.systemUTC(), () -> ThreadLocalRandom.current().nextDouble());
    }

    public XFetchCache(int maxSize, Duration ttl, double beta) {
        this(maxSize, ttl, beta, Clock.systemUTC(), () -> ThreadLocalRandom.current().nextDouble());
    }

    public XFetchCache(int maxSize, Duration ttl, double beta, Clock clock, DoubleSupplier randomSupplier) {
        if (maxSize <= 0) {
            throw new IllegalArgumentException("maxSize must be positive: " + maxSize);
        }
        Objects.requireNonNull(ttl, "ttl must not be null");
        if (ttl.isNegative() || ttl.isZero()) {
            throw new IllegalArgumentException("ttl must be positive: " + ttl);
        }
        if (Double.isNaN(beta) || Double.isInfinite(beta) || beta <= 0.0) {
            throw new IllegalArgumentException("beta must be finite and positive: " + beta);
        }
        this.maxSize = maxSize;
        this.ttl = ttl;
        this.beta = beta;
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
        this.randomSupplier = Objects.requireNonNull(randomSupplier, "randomSupplier must not be null");
        this.cache = new LinkedHashMap<>(Math.min(maxSize, 64), 0.75f, true);
    }

    /**
     * Evaluates the XFetch probabilistic early-expiration predicate:
     * {@code now - delta * beta * ln(rand) >= expiry}.
     */
    public static boolean shouldTriggerEarlyExpiration(
            Instant now,
            Duration delta,
            double beta,
            Instant expiry,
            double rand
    ) {
        Objects.requireNonNull(now, "now must not be null");
        Objects.requireNonNull(delta, "delta must not be null");
        Objects.requireNonNull(expiry, "expiry must not be null");
        if (!now.isBefore(expiry)) {
            return true;
        }
        long deltaNanos = delta.toNanos();
        if (deltaNanos <= 0L) {
            return false;
        }
        double clampedRand = Math.max(Double.MIN_NORMAL, Math.min(1.0, rand));
        double earlyGapNanos = -((double) deltaNanos) * beta * Math.log(clampedRand);
        long remainingNanos = Duration.between(now, expiry).toNanos();
        return earlyGapNanos >= remainingNanos;
    }

    /**
     * Retrieves {@code key} from cache, or computes/refreshes it using {@code loader} when missing,
     * expired, or selected for probabilistic early expiration by XFetch.
     */
    public V get(K key, Function<K, V> loader) {
        Objects.requireNonNull(key, "key must not be null");
        Objects.requireNonNull(loader, "loader must not be null");

        Entry<V> entry;
        synchronized (cacheLock) {
            entry = cache.get(key);
        }

        if (entry != null) {
            Instant now = clock.instant();
            if (!now.isBefore(entry.expiresAt)) {
                misses.increment();
                expiredRecomputations.increment();
                return computeAndStore(key, loader);
            }
            if (shouldTriggerEarlyExpiration(now, entry.delta, beta, entry.expiresAt, randomSupplier.getAsDouble())) {
                earlyRecomputations.increment();
                return computeAndStore(key, loader);
            }
            hits.increment();
            return entry.value;
        }

        misses.increment();
        return computeAndStore(key, loader);
    }

    /**
     * Explicitly seeds a key with an associated compute duration {@code delta}.
     */
    public void put(K key, V value, Duration computeDelta) {
        Objects.requireNonNull(key, "key must not be null");
        Objects.requireNonNull(value, "value must not be null");
        Objects.requireNonNull(computeDelta, "computeDelta must not be null");
        if (computeDelta.isNegative()) {
            throw new IllegalArgumentException("computeDelta must be non-negative: " + computeDelta);
        }
        putLocal(key, value, computeDelta, clock.instant());
    }

    /**
     * Explicitly seeds a key with zero recorded compute duration.
     */
    public void put(K key, V value) {
        put(key, value, Duration.ZERO);
    }

    /**
     * Returns the last recorded compute duration {@code delta} for {@code key} if present in cache.
     */
    public Optional<Duration> getLastDelta(K key) {
        Objects.requireNonNull(key, "key must not be null");
        synchronized (cacheLock) {
            Entry<V> entry = cache.get(key);
            return entry == null ? Optional.empty() : Optional.of(entry.delta);
        }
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

    public int size() {
        synchronized (cacheLock) {
            return cache.size();
        }
    }

    public double beta() {
        return beta;
    }

    public XFetchStats stats() {
        return new XFetchStats(
                hits.sum(),
                misses.sum(),
                earlyRecomputations.sum(),
                expiredRecomputations.sum(),
                evictions.sum()
        );
    }

    private V computeAndStore(K key, Function<K, V> loader) {
        Instant start = clock.instant();
        V value = Objects.requireNonNull(loader.apply(key), "loader returned null");
        Instant end = clock.instant();
        Duration delta = Duration.between(start, end);
        if (delta.isNegative()) {
            delta = Duration.ZERO;
        }
        putLocal(key, value, delta, end);
        return value;
    }

    private void putLocal(K key, V value, Duration delta, Instant now) {
        Instant expiresAt = now.plus(ttl);
        synchronized (cacheLock) {
            cache.put(key, new Entry<>(value, delta, expiresAt));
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

    private record Entry<V>(V value, Duration delta, Instant expiresAt) {
    }
}

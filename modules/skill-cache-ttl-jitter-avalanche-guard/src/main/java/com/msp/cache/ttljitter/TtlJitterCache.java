package com.msp.cache.ttljitter;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.DoubleSupplier;

/**
 * Cache avalanche guard spreading expiration times via bounded randomized TTL jitter (Pure Java 21).
 */
public final class TtlJitterCache<K, V> {

    private record Entry<V>(V value, Instant expiresAt) {
    }

    private final Duration baseTtl;
    private final double jitterRatio;
    private final Clock clock;
    private final DoubleSupplier randomUnit; // returns [0.0, 1.0)
    private final Map<K, Entry<V>> store = new ConcurrentHashMap<>();

    public TtlJitterCache(Duration baseTtl, double jitterRatio) {
        this(baseTtl, jitterRatio, Clock.systemUTC(), () -> ThreadLocalRandom.current().nextDouble());
    }

    public TtlJitterCache(Duration baseTtl, double jitterRatio, Clock clock, DoubleSupplier randomUnit) {
        this.baseTtl = Objects.requireNonNull(baseTtl, "baseTtl");
        if (baseTtl.isNegative() || baseTtl.isZero()) throw new IllegalArgumentException("baseTtl must be positive");
        if (jitterRatio < 0.0 || jitterRatio >= 1.0) throw new IllegalArgumentException("jitterRatio must be in [0.0, 1.0)");
        this.jitterRatio = jitterRatio;
        this.clock = Objects.requireNonNull(clock, "clock");
        this.randomUnit = Objects.requireNonNull(randomUnit, "randomUnit");
    }

    public Instant put(K key, V value) {
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(value, "value");
        long baseMs = baseTtl.toMillis();
        double u = Math.max(0.0, Math.min(1.0, randomUnit.getAsDouble()));
        // Maps u in [0, 1] -> factor in [1 - jitterRatio, 1 + jitterRatio]
        double factor = (1.0 - jitterRatio) + (2.0 * jitterRatio * u);
        long effectiveMs = Math.max(1L, Math.round(baseMs * factor));
        Instant expiresAt = clock.instant().plusMillis(effectiveMs);
        store.put(key, new Entry<>(value, expiresAt));
        return expiresAt;
    }

    public Optional<V> get(K key) {
        Objects.requireNonNull(key, "key");
        Entry<V> e = store.get(key);
        if (e == null) return Optional.empty();
        if (!e.expiresAt().isAfter(clock.instant())) {
            store.remove(key, e);
            return Optional.empty();
        }
        return Optional.of(e.value());
    }

    public Optional<Instant> expiresAt(K key) {
        Entry<V> e = store.get(Objects.requireNonNull(key, "key"));
        return e == null ? Optional.empty() : Optional.of(e.expiresAt());
    }

    public int size() {
        Instant now = clock.instant();
        store.entrySet().removeIf(e -> !e.getValue().expiresAt().isAfter(now));
        return store.size();
    }
}

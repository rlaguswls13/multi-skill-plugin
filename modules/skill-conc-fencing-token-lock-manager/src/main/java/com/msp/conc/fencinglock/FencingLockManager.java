package com.msp.conc.fencinglock;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Thread-safe keyed lock manager issuing strictly monotonically increasing 64-bit fencing tokens
 * to prevent split-brain writes after GC pauses or network partitions.
 */
public final class FencingLockManager {

    private final Clock clock;
    private final AtomicLong tokenSequence = new AtomicLong(0L);
    private final ConcurrentHashMap<String, FencingLease> activeLeases = new ConcurrentHashMap<>();

    public FencingLockManager() {
        this(Clock.systemUTC());
    }

    public FencingLockManager(Clock clock) {
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
    }

    /**
     * Acquires an indefinite exclusive lease for {@code key}, throwing {@link IllegalStateException}
     * if the key is currently held by an active lease.
     */
    public FencingLease acquire(String key) {
        return tryAcquire(key).orElseThrow(
                () -> new IllegalStateException("Lock already held for key: " + key));
    }

    /**
     * Acquires an exclusive lease with a TTL for {@code key}, throwing {@link IllegalStateException}
     * if the key is currently held by an unexpired lease.
     */
    public FencingLease acquire(String key, Duration ttl) {
        return tryAcquire(key, ttl).orElseThrow(
                () -> new IllegalStateException("Lock already held for key: " + key));
    }

    /**
     * Attempts to acquire an indefinite exclusive lease for {@code key}.
     */
    public Optional<FencingLease> tryAcquire(String key) {
        return tryAcquireInternal(key, null);
    }

    /**
     * Attempts to acquire an exclusive lease for {@code key} that expires after {@code ttl}.
     */
    public Optional<FencingLease> tryAcquire(String key, Duration ttl) {
        Objects.requireNonNull(ttl, "ttl must not be null");
        if (ttl.isZero() || ttl.isNegative()) {
            throw new IllegalArgumentException("ttl must be positive, got: " + ttl);
        }
        return tryAcquireInternal(key, ttl);
    }

    private Optional<FencingLease> tryAcquireInternal(String key, Duration ttl) {
        validateKey(key);
        Instant now = clock.instant();
        Instant expiresAt = (ttl == null) ? Instant.MAX : now.plus(ttl);
        AtomicReference<FencingLease> acquired = new AtomicReference<>();

        activeLeases.compute(key, (k, existing) -> {
            if (existing != null && !existing.isExpired(now)) {
                return existing;
            }
            long nextToken = tokenSequence.incrementAndGet();
            FencingLease lease = new FencingLease(k, nextToken, now, expiresAt, this);
            acquired.set(lease);
            return lease;
        });

        return Optional.ofNullable(acquired.get());
    }

    /**
     * Releases the lock only if {@code lease} is still the active holder (matched by token).
     *
     * @return {@code true} if released, {@code false} if already released or superseded by a newer lease.
     */
    public boolean release(FencingLease lease) {
        Objects.requireNonNull(lease, "lease must not be null");
        AtomicReference<Boolean> released = new AtomicReference<>(false);
        activeLeases.computeIfPresent(lease.key(), (k, current) -> {
            if (current.token() == lease.token()) {
                released.set(true);
                return null;
            }
            return current;
        });
        return released.get();
    }

    public boolean isLocked(String key) {
        validateKey(key);
        FencingLease current = activeLeases.get(key);
        return current != null && !current.isExpired(clock.instant());
    }

    boolean isActiveLease(FencingLease lease) {
        FencingLease current = activeLeases.get(lease.key());
        return current != null && current.token() == lease.token() && !current.isExpired(clock.instant());
    }

    public long currentTokenCounter() {
        return tokenSequence.get();
    }

    private static void validateKey(String key) {
        if (key == null || key.isBlank()) {
            throw new IllegalArgumentException("key must not be null or blank");
        }
    }
}

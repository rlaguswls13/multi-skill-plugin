package com.msp.cloud.miglock;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Coordinates single-execution schema migrations across multiple instances using
 * fencing tokens, TTL lease expiration, and owner-verified release.
 */
public final class MigrationLockCoordinator {

    public record LockLease(String ownerId, long fencingToken, Instant acquiredAt, Instant expiresAt) {}

    private final Clock clock;
    private final AtomicLong tokenSeq = new AtomicLong();
    private LockLease activeLease;

    public MigrationLockCoordinator(Clock clock) {
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
    }

    public synchronized Optional<LockLease> tryAcquire(String ownerId, Duration ttl) {
        Objects.requireNonNull(ownerId, "ownerId must not be null");
        Objects.requireNonNull(ttl, "ttl must not be null");
        if (ownerId.isBlank() || ttl.isZero() || ttl.isNegative()) {
            throw new IllegalArgumentException("ownerId must be non-blank and ttl > 0");
        }
        Instant now = clock.instant();
        if (activeLease != null && activeLease.expiresAt().isAfter(now)) {
            return Optional.empty();
        }
        activeLease = new LockLease(ownerId, tokenSeq.incrementAndGet(), now, now.plus(ttl));
        return Optional.of(activeLease);
    }

    public synchronized boolean renew(String ownerId, long fencingToken, Duration ttl) {
        Instant now = clock.instant();
        if (activeLease == null || !activeLease.ownerId().equals(ownerId)
                || activeLease.fencingToken() != fencingToken || !activeLease.expiresAt().isAfter(now)) {
            return false;
        }
        activeLease = new LockLease(ownerId, fencingToken, activeLease.acquiredAt(), now.plus(ttl));
        return true;
    }

    public synchronized boolean release(String ownerId, long fencingToken) {
        if (activeLease == null || !activeLease.ownerId().equals(ownerId)
                || activeLease.fencingToken() != fencingToken) {
            return false;
        }
        activeLease = null;
        return true;
    }

    public synchronized Optional<LockLease> currentLease() {
        Instant now = clock.instant();
        if (activeLease == null || !activeLease.expiresAt().isAfter(now)) {
            return Optional.empty();
        }
        return Optional.of(activeLease);
    }
}

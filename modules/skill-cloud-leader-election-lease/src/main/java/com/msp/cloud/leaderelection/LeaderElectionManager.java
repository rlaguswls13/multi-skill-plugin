package com.msp.cloud.leaderelection;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * CAS lease-based distributed leader election state machine with monotonic fencing tokens (Pure Java 21).
 */
public final class LeaderElectionManager {

    public record Lease(String resourceName, String leaderId, long fencingToken,
                        Instant acquiredAt, Instant expiresAt) {
        public boolean isExpiredAt(Instant now) {
            return !expiresAt.isAfter(now);
        }
    }

    public interface LeaseStore {
        Optional<Lease> get(String resourceName);
        boolean compareAndSet(String resourceName, Lease expected, Lease updated);
    }

    public static final class InMemoryLeaseStore implements LeaseStore {
        private final ConcurrentHashMap<String, Lease> leases = new ConcurrentHashMap<>();

        @Override
        public Optional<Lease> get(String resourceName) {
            return Optional.ofNullable(leases.get(resourceName));
        }

        @Override
        public boolean compareAndSet(String resourceName, Lease expected, Lease updated) {
            if (expected == null) {
                return updated != null && leases.putIfAbsent(resourceName, updated) == null;
            }
            if (updated == null) {
                return leases.remove(resourceName, expected);
            }
            return leases.replace(resourceName, expected, updated);
        }
    }

    private final LeaseStore store;
    private final Clock clock;
    private final AtomicLong tokenSeq = new AtomicLong(0);

    public LeaderElectionManager() {
        this(new InMemoryLeaseStore(), Clock.systemUTC());
    }

    public LeaderElectionManager(LeaseStore store, Clock clock) {
        this.store = Objects.requireNonNull(store, "store");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    public Optional<Lease> tryAcquire(String resourceName, String candidateId, Duration leaseDuration) {
        Objects.requireNonNull(resourceName, "resourceName");
        Objects.requireNonNull(candidateId, "candidateId");
        if (leaseDuration == null || leaseDuration.isZero() || leaseDuration.isNegative()) {
            throw new IllegalArgumentException("leaseDuration must be positive");
        }
        Instant now = clock.instant();
        Lease current = store.get(resourceName).orElse(null);

        if (current != null && !current.isExpiredAt(now)) {
            if (current.leaderId().equals(candidateId)) {
                Lease renewed = new Lease(resourceName, candidateId, current.fencingToken(),
                        current.acquiredAt(), now.plus(leaseDuration));
                return store.compareAndSet(resourceName, current, renewed) ? Optional.of(renewed) : Optional.empty();
            }
            return Optional.empty();
        }

        long nextToken = Math.max(tokenSeq.incrementAndGet(), current == null ? 1L : current.fencingToken() + 1L);
        tokenSeq.accumulateAndGet(nextToken, Math::max);
        Lease fresh = new Lease(resourceName, candidateId, nextToken, now, now.plus(leaseDuration));
        return store.compareAndSet(resourceName, current, fresh) ? Optional.of(fresh) : Optional.empty();
    }

    public Optional<Lease> renew(String resourceName, String leaderId, long expectedFencingToken, Duration leaseDuration) {
        Instant now = clock.instant();
        Lease current = store.get(resourceName).orElse(null);
        if (current == null || current.isExpiredAt(now)) {
            return Optional.empty();
        }
        if (!current.leaderId().equals(leaderId) || current.fencingToken() != expectedFencingToken) {
            return Optional.empty();
        }
        Lease renewed = new Lease(resourceName, leaderId, current.fencingToken(),
                current.acquiredAt(), now.plus(leaseDuration));
        return store.compareAndSet(resourceName, current, renewed) ? Optional.of(renewed) : Optional.empty();
    }

    public boolean stepDown(String resourceName, String leaderId, long expectedFencingToken) {
        Lease current = store.get(resourceName).orElse(null);
        if (current == null || !current.leaderId().equals(leaderId) || current.fencingToken() != expectedFencingToken) {
            return false;
        }
        return store.compareAndSet(resourceName, current, null);
    }

    public Optional<Lease> currentLeader(String resourceName) {
        Instant now = clock.instant();
        return store.get(resourceName).filter(l -> !l.isExpiredAt(now));
    }

    public boolean isValidFencingToken(String resourceName, long fencingToken) {
        return currentLeader(resourceName).map(l -> l.fencingToken() == fencingToken).orElse(false);
    }
}

package com.msp.conc.leasewatchdog;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;

/**
 * Deterministic lease renewal watchdog that tracks active distributed lock leases,
 * renews leases approaching expiry before TTL elapses, and evicts leases when renewal fails.
 */
public final class LeaseRenewalWatchdog {

    public record LeaseSnapshot(String key, Instant expiresAt, int renewCount, boolean active) {}

    private static final class LeaseEntry {
        final Duration ttl;
        final double renewRatio;
        final BooleanSupplier renewer;
        volatile Instant expiresAt;
        final AtomicInteger renewCount = new AtomicInteger(0);

        LeaseEntry(Duration ttl, double renewRatio, BooleanSupplier renewer, Instant expiresAt) {
            this.ttl = ttl;
            this.renewRatio = renewRatio;
            this.renewer = renewer;
            this.expiresAt = expiresAt;
        }
    }

    private final Clock clock;
    private final ConcurrentHashMap<String, LeaseEntry> leases = new ConcurrentHashMap<>();

    public LeaseRenewalWatchdog(Clock clock) {
        this.clock = Objects.requireNonNull(clock, "clock cannot be null");
    }

    public void register(String key, Duration ttl, double renewRatio, BooleanSupplier renewer) {
        Objects.requireNonNull(key, "key cannot be null");
        Objects.requireNonNull(ttl, "ttl cannot be null");
        Objects.requireNonNull(renewer, "renewer cannot be null");
        if (ttl.isZero() || ttl.isNegative()) {
            throw new IllegalArgumentException("ttl must be positive");
        }
        if (renewRatio <= 0.0 || renewRatio >= 1.0) {
            throw new IllegalArgumentException("renewRatio must be in (0, 1)");
        }
        leases.put(key, new LeaseEntry(ttl, renewRatio, renewer, clock.instant().plus(ttl)));
    }

    public int tick() {
        Instant now = clock.instant();
        int renewed = 0;
        for (var entry : leases.entrySet()) {
            LeaseEntry lease = entry.getValue();
            if (!now.isBefore(lease.expiresAt)) {
                leases.remove(entry.getKey());
                continue;
            }
            long remainingMs = Duration.between(now, lease.expiresAt).toMillis();
            long renewThresholdMs = (long) (lease.ttl.toMillis() * (1.0 - lease.renewRatio));
            if (remainingMs <= renewThresholdMs) {
                if (lease.renewer.getAsBoolean()) {
                    lease.expiresAt = now.plus(lease.ttl);
                    lease.renewCount.incrementAndGet();
                    renewed++;
                } else {
                    leases.remove(entry.getKey());
                }
            }
        }
        return renewed;
    }

    public boolean revoke(String key) {
        return leases.remove(key) != null;
    }

    public boolean isHeld(String key) {
        LeaseEntry entry = leases.get(key);
        return entry != null && clock.instant().isBefore(entry.expiresAt);
    }

    public LeaseSnapshot inspect(String key) {
        LeaseEntry entry = leases.get(key);
        if (entry == null) {
            return new LeaseSnapshot(key, Instant.EPOCH, 0, false);
        }
        boolean active = clock.instant().isBefore(entry.expiresAt);
        return new LeaseSnapshot(key, entry.expiresAt, entry.renewCount.get(), active);
    }
}

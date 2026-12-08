package com.msp.conc.fencinglock;

import java.time.Instant;
import java.util.Objects;

/**
 * Exclusive keyed lease carrying a strictly monotonically increasing 64-bit fencing token.
 *
 * <p>Closing or releasing a stale/expired lease never releases a newer holder's lock.
 */
public final class FencingLease implements AutoCloseable {

    private final String key;
    private final long token;
    private final Instant acquiredAt;
    private final Instant expiresAt;
    private final FencingLockManager manager;

    FencingLease(String key, long token, Instant acquiredAt, Instant expiresAt, FencingLockManager manager) {
        this.key = Objects.requireNonNull(key, "key must not be null");
        this.token = token;
        this.acquiredAt = Objects.requireNonNull(acquiredAt, "acquiredAt must not be null");
        this.expiresAt = Objects.requireNonNull(expiresAt, "expiresAt must not be null");
        this.manager = Objects.requireNonNull(manager, "manager must not be null");
    }

    public String key() {
        return key;
    }

    public long token() {
        return token;
    }

    public Instant acquiredAt() {
        return acquiredAt;
    }

    /**
     * Lease expiration instant ({@link Instant#MAX} for indefinite leases).
     */
    public Instant expiresAt() {
        return expiresAt;
    }

    public boolean isExpired(Instant now) {
        Objects.requireNonNull(now, "now must not be null");
        return !expiresAt.equals(Instant.MAX) && !now.isBefore(expiresAt);
    }

    public boolean isActive() {
        return manager.isActiveLease(this);
    }

    public boolean release() {
        return manager.release(this);
    }

    @Override
    public void close() {
        release();
    }

    @Override
    public String toString() {
        return "FencingLease[key=" + key + ", token=" + token + ", expiresAt=" + expiresAt + "]";
    }
}

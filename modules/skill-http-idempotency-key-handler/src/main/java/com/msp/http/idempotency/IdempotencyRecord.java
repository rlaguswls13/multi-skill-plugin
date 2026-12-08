package com.msp.http.idempotency;

import java.time.Instant;
import java.util.Objects;

/**
 * Stored state entry for an Idempotency-Key.
 */
public record IdempotencyRecord(
        String key,
        String requestFingerprint,
        IdempotencyStatus status,
        CachedHttpResponse response,
        Instant createdAt,
        Instant expiresAt
) {
    public IdempotencyRecord {
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(requestFingerprint, "requestFingerprint");
        Objects.requireNonNull(status, "status");
        Objects.requireNonNull(createdAt, "createdAt");
        Objects.requireNonNull(expiresAt, "expiresAt");
    }

    public boolean isExpired(Instant now) {
        return !now.isBefore(expiresAt);
    }
}

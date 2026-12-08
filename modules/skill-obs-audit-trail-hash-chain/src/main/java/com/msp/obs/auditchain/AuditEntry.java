package com.msp.obs.auditchain;

import java.time.Instant;
import java.util.Objects;

/**
 * Immutable entry in a SHA-256 hash-chained audit trail.
 */
public record AuditEntry(
        long index,
        Instant timestamp,
        String actor,
        String action,
        String payload,
        String previousHash,
        String hash
) {
    public AuditEntry {
        if (index < 0) {
            throw new IllegalArgumentException("index must be >= 0: " + index);
        }
        Objects.requireNonNull(timestamp, "timestamp must not be null");
        Objects.requireNonNull(actor, "actor must not be null");
        Objects.requireNonNull(action, "action must not be null");
        Objects.requireNonNull(payload, "payload must not be null");
        Objects.requireNonNull(previousHash, "previousHash must not be null");
        Objects.requireNonNull(hash, "hash must not be null");
    }
}

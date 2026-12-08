package com.msp.http.idempotency;

/**
 * Lifecycle states of an IETF Idempotency-Key record.
 */
public enum IdempotencyStatus {
    IN_PROGRESS,
    COMPLETED,
    FAILED
}

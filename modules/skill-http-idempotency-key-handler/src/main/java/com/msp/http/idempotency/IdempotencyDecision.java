package com.msp.http.idempotency;

/**
 * Decision returned when attempting to acquire an Idempotency-Key lock.
 */
public record IdempotencyDecision(
        Action action,
        int suggestedHttpStatus,
        CachedHttpResponse cachedResponse,
        String reason
) {
    public enum Action {
        PROCEED,
        REPLAY,
        CONFLICT_IN_PROGRESS,
        UNPROCESSABLE_FINGERPRINT_MISMATCH
    }

    public static IdempotencyDecision proceed() {
        return new IdempotencyDecision(Action.PROCEED, 200, null, "Acquired new idempotency lock");
    }

    public static IdempotencyDecision replay(CachedHttpResponse cachedResponse) {
        return new IdempotencyDecision(
                Action.REPLAY,
                cachedResponse.statusCode(),
                cachedResponse,
                "Replaying cached response for completed idempotency key"
        );
    }

    public static IdempotencyDecision conflictInProgress() {
        return new IdempotencyDecision(
                Action.CONFLICT_IN_PROGRESS,
                409,
                null,
                "A request with this Idempotency-Key is currently in progress"
        );
    }

    public static IdempotencyDecision fingerprintMismatch() {
        return new IdempotencyDecision(
                Action.UNPROCESSABLE_FINGERPRINT_MISMATCH,
                422,
                null,
                "Idempotency-Key reused with a different request payload fingerprint"
        );
    }
}

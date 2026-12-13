package com.msp.http.webhookreplay;

import java.util.Objects;

/**
 * Result of a webhook replay window and delivery-ID check.
 */
public record ReplayCheckResult(
        boolean accepted,
        ReplayCheckStatus status,
        String deliveryId,
        long skewSeconds,
        String reason
) {
    public ReplayCheckResult {
        Objects.requireNonNull(status, "status");
        Objects.requireNonNull(reason, "reason");
    }

    public static ReplayCheckResult accepted(String deliveryId, long skewSeconds) {
        return new ReplayCheckResult(true, ReplayCheckStatus.ACCEPTED, deliveryId, skewSeconds, "OK");
    }

    public static ReplayCheckResult rejected(
            ReplayCheckStatus status,
            String deliveryId,
            long skewSeconds,
            String reason
    ) {
        return new ReplayCheckResult(false, status, deliveryId, skewSeconds, reason);
    }
}

package com.msp.conc.aimd;

/**
 * Point-in-time metrics snapshot of an {@link AimdConcurrencyLimiter}.
 */
public record AimdSnapshot(
        int currentLimit,
        int inFlight,
        long totalAcquired,
        long totalRejected,
        long totalDropped
) {
}

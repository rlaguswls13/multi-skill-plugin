package com.msp.conc.gradient2;

/**
 * Point-in-time telemetry snapshot of a {@link Gradient2ConcurrencyLimiter}.
 */
public record Gradient2Snapshot(
        int currentLimit,
        double estimatedLimit,
        int inFlight,
        double shortRttNanos,
        double longRttNanos,
        double lastGradient,
        long totalAcquired,
        long totalRejected,
        long totalDropped
) {
}

package com.msp.conc.codel;

/**
 * Telemetry snapshot of a {@link CodelQueueDropper}.
 */
public record CodelSnapshot(
        int queueDepth,
        boolean dropping,
        int dropCount,
        long lastSojournNanos,
        long totalEnqueued,
        long totalDelivered,
        long totalSojournDropped,
        long totalCapacityDropped
) {
}

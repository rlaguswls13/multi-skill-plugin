package com.msp.conc.vactor;

/**
 * Immutable telemetry snapshot for an {@link ActorMailbox}.
 */
public record ActorStats(
        String name,
        boolean accepting,
        boolean terminated,
        int pendingMessages,
        long processedCount,
        long failedCount,
        long rejectedCount
) {
}

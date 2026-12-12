package com.msp.msg.projection;

/**
 * Summary of a projection catch-up or reset-and-replay execution.
 */
public record ProjectionRunResult(
        String projectionName,
        long startSequence,
        long endSequence,
        long eventsProcessed,
        int batchesExecuted,
        boolean resetPerformed
) {
}

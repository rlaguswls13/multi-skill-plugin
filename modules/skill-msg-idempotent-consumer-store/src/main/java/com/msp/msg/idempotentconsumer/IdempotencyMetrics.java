package com.msp.msg.idempotentconsumer;

/**
 * Snapshot of idempotent consumer processing metrics.
 */
public record IdempotencyMetrics(
        long processedCount,
        long duplicateCount,
        long failedCount,
        long expiredCount,
        int activeKeyCount
) {
}

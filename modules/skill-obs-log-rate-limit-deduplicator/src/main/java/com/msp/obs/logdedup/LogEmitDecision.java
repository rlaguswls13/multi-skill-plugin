package com.msp.obs.logdedup;

/**
 * Result of a deduplication check for a specific log key.
 */
public record LogEmitDecision(
        DeduplicationDecision decision,
        String logKey,
        long suppressedCountFromPreviousWindow,
        long currentWindowEmittedCount
) {
    public boolean shouldEmit() {
        return decision == DeduplicationDecision.EMIT;
    }

    public boolean hasSuppressedSummary() {
        return suppressedCountFromPreviousWindow > 0;
    }

    public String formatMessage(String originalMessage) {
        String base = originalMessage == null ? "" : originalMessage;
        if (!hasSuppressedSummary()) {
            return base;
        }
        return base + " [suppressed " + suppressedCountFromPreviousWindow + " duplicate logs in previous window]";
    }
}

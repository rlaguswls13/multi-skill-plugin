package com.msp.obs.apdex;

/**
 * Immutable snapshot of an Apdex calculation.
 */
public record ApdexReport(
        double thresholdMs,
        long satisfiedCount,
        long toleratingCount,
        long frustratedCount,
        long totalCount,
        double score,
        ApdexRating rating
) {
}

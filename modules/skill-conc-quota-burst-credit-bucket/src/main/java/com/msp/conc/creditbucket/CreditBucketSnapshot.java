package com.msp.conc.creditbucket;

/**
 * Immutable telemetry snapshot of a {@link QuotaBurstCreditBucket}.
 */
public record CreditBucketSnapshot(
        double creditBalance,
        double maxCreditBalance,
        double baselineTokens,
        double burstTokens,
        long baselineAcceptedCount,
        long burstAcceptedCount,
        long rejectedCount,
        double totalCreditsEarned,
        double totalCreditsSpent
) {
    public long totalAcceptedCount() {
        return baselineAcceptedCount + burstAcceptedCount;
    }

    public boolean isCreditDepleted() {
        return creditBalance <= 1e-9;
    }
}

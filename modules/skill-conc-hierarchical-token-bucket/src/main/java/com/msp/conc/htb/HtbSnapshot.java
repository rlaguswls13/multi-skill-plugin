package com.msp.conc.htb;

/**
 * Immutable telemetry snapshot for a single node in a {@link HierarchicalTokenBucket}.
 */
public record HtbSnapshot(
        String nodeId,
        String parentId,
        double guaranteedTokens,
        double ceilingTokens,
        long acceptedGuaranteedCount,
        long acceptedBorrowedCount,
        long rejectedCount
) {
    public long totalAcceptedCount() {
        return acceptedGuaranteedCount + acceptedBorrowedCount;
    }
}

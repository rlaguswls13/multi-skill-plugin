package com.msp.obs.auditchain;

/**
 * Result of verifying an {@link AuditTrailHashChain}.
 * When {@code valid} is {@code true}, {@code tamperedIndex} is {@code -1}.
 */
public record ChainVerificationResult(
        boolean valid,
        int verifiedCount,
        int tamperedIndex,
        String reason
) {
    public static ChainVerificationResult ok(int verifiedCount) {
        return new ChainVerificationResult(true, verifiedCount, -1, "OK");
    }

    public static ChainVerificationResult tampered(int verifiedCount, int tamperedIndex, String reason) {
        return new ChainVerificationResult(false, verifiedCount, tamperedIndex, reason);
    }
}

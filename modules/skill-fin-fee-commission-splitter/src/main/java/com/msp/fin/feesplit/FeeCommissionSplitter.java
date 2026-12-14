package com.msp.fin.feesplit;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Marketplace payment fee &amp; commission splitter conserving exact minor units across platform, PG, tax, and seller payout (Pure Java 21).
 */
public final class FeeCommissionSplitter {

    public record FeePolicy(int platformFeeBps, long platformFixedFee, int pgFeeBps, int vatOnFeeBps) {
        public FeePolicy {
            if (platformFeeBps < 0 || platformFixedFee < 0 || pgFeeBps < 0 || vatOnFeeBps < 0) {
                throw new IllegalArgumentException("Fee rates must be non-negative");
            }
        }
    }

    public record SplitBreakdown(long grossAmount, long platformFee, long pgFee, long feeVat, long sellerPayout) {
        public boolean isBalanced() {
            return platformFee + pgFee + feeVat + sellerPayout == grossAmount;
        }
    }

    private FeeCommissionSplitter() {
    }

    public static SplitBreakdown split(long grossAmount, FeePolicy policy) {
        if (grossAmount < 0) throw new IllegalArgumentException("grossAmount must be >= 0");
        long platformPct = bpsOf(grossAmount, policy.platformFeeBps());
        long platformFee = platformPct + policy.platformFixedFee();
        long pgFee = bpsOf(grossAmount, policy.pgFeeBps());
        long feeVat = bpsOf(platformFee + pgFee, policy.vatOnFeeBps());
        long sellerPayout = grossAmount - platformFee - pgFee - feeVat;
        return new SplitBreakdown(grossAmount, platformFee, pgFee, feeVat, sellerPayout);
    }

    private static long bpsOf(long amount, int bps) {
        if (bps == 0 || amount == 0) return 0L;
        return BigDecimal.valueOf(amount)
                .multiply(BigDecimal.valueOf(bps))
                .divide(BigDecimal.valueOf(10_000L), 0, RoundingMode.HALF_UP)
                .longValueExact();
    }
}

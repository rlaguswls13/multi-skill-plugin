package com.msp.conc.creditbucket;

/**
 * Configuration for an AWS T-series style {@link QuotaBurstCreditBucket}.
 *
 * @param baselineRatePerSecond steady-state sustained rate (tokens/second, > 0)
 * @param burstRatePerSecond    maximum burst rate when spending credits (tokens/second, >= baseline)
 * @param maxCreditBalance      maximum accumulated credit balance (> 0)
 * @param initialCreditBalance  starting credit balance ([0, maxCreditBalance])
 * @param baselineBurstCapacity short-term capacity for the baseline token bucket (>= 1.0)
 */
public record BurstCreditConfig(
        double baselineRatePerSecond,
        double burstRatePerSecond,
        double maxCreditBalance,
        double initialCreditBalance,
        double baselineBurstCapacity
) {
    public BurstCreditConfig {
        if (!Double.isFinite(baselineRatePerSecond) || baselineRatePerSecond <= 0.0) {
            throw new IllegalArgumentException("baselineRatePerSecond must be finite and > 0");
        }
        if (!Double.isFinite(burstRatePerSecond) || burstRatePerSecond < baselineRatePerSecond) {
            throw new IllegalArgumentException("burstRatePerSecond must be finite and >= baselineRatePerSecond");
        }
        if (!Double.isFinite(maxCreditBalance) || maxCreditBalance <= 0.0) {
            throw new IllegalArgumentException("maxCreditBalance must be finite and > 0");
        }
        if (!Double.isFinite(initialCreditBalance) || initialCreditBalance < 0.0 || initialCreditBalance > maxCreditBalance) {
            throw new IllegalArgumentException("initialCreditBalance must be in [0, maxCreditBalance]");
        }
        if (!Double.isFinite(baselineBurstCapacity) || baselineBurstCapacity < 1.0) {
            throw new IllegalArgumentException("baselineBurstCapacity must be finite and >= 1.0");
        }
    }

    public static BurstCreditConfig of(
            double baselineRatePerSecond,
            double burstRatePerSecond,
            double maxCreditBalance,
            double initialCreditBalance
    ) {
        return new BurstCreditConfig(
                baselineRatePerSecond,
                burstRatePerSecond,
                maxCreditBalance,
                initialCreditBalance,
                Math.max(1.0, baselineRatePerSecond)
        );
    }
}

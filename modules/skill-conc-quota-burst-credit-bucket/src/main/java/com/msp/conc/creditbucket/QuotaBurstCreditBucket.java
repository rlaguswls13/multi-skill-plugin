package com.msp.conc.creditbucket;

import java.util.Objects;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.LongSupplier;

/**
 * AWS T-series style burst credit bucket limiter.
 *
 * <p>During idle or sub-baseline periods, unused baseline allowance overflows into a burst
 * credit balance up to {@code maxCreditBalance}. During traffic spikes, requests above baseline
 * spend accumulated credits up to {@code burstRatePerSecond}. Once credits are depleted, throughput
 * smoothly falls back to {@code baselineRatePerSecond}.
 */
public final class QuotaBurstCreditBucket {

    private static final double NANOS_PER_SECOND = 1_000_000_000.0;

    private final BurstCreditConfig config;
    private final LongSupplier nanoClock;
    private final ReentrantLock lock = new ReentrantLock();

    private final double burstBucketCapacity;
    private double baselineTokens;
    private double burstTokens;
    private double creditBalance;
    private long lastRefillNanos;

    private long baselineAcceptedCount;
    private long burstAcceptedCount;
    private long rejectedCount;
    private double totalCreditsEarned;
    private double totalCreditsSpent;

    public QuotaBurstCreditBucket(BurstCreditConfig config) {
        this(config, System::nanoTime);
    }

    public QuotaBurstCreditBucket(BurstCreditConfig config, LongSupplier nanoClock) {
        this.config = Objects.requireNonNull(config, "config must not be null");
        this.nanoClock = Objects.requireNonNull(nanoClock, "nanoClock must not be null");
        this.burstBucketCapacity = Math.max(config.baselineBurstCapacity(), config.burstRatePerSecond());
        this.baselineTokens = config.baselineBurstCapacity();
        this.burstTokens = this.burstBucketCapacity;
        this.creditBalance = config.initialCreditBalance();
        this.lastRefillNanos = this.nanoClock.getAsLong();
    }

    public BurstCreditConfig config() {
        return config;
    }

    public boolean tryAcquire() {
        return acquireWithDetail(1.0).isAccepted();
    }

    public boolean tryAcquire(double cost) {
        return acquireWithDetail(cost).isAccepted();
    }

    public CreditAcquireResult acquireWithDetail(double cost) {
        if (!Double.isFinite(cost) || cost <= 0.0) {
            throw new IllegalArgumentException("cost must be finite and > 0");
        }
        lock.lock();
        try {
            refill(nanoClock.getAsLong());

            if (cost > burstTokens + 1e-12) {
                rejectedCount++;
                return CreditAcquireResult.REJECTED;
            }

            if (baselineTokens + 1e-12 >= cost) {
                baselineTokens = Math.max(0.0, baselineTokens - cost);
                burstTokens = Math.max(0.0, burstTokens - cost);
                baselineAcceptedCount++;
                return CreditAcquireResult.ACCEPTED_BASELINE;
            }

            double availableBaseline = Math.max(0.0, baselineTokens);
            double creditNeeded = cost - availableBaseline;
            if (creditBalance + 1e-12 >= creditNeeded) {
                baselineTokens = 0.0;
                creditBalance = Math.max(0.0, creditBalance - creditNeeded);
                burstTokens = Math.max(0.0, burstTokens - cost);
                totalCreditsSpent += creditNeeded;
                burstAcceptedCount++;
                return CreditAcquireResult.ACCEPTED_BURST_CREDIT;
            }

            rejectedCount++;
            return CreditAcquireResult.REJECTED;
        } finally {
            lock.unlock();
        }
    }

    public double currentCreditBalance() {
        lock.lock();
        try {
            refill(nanoClock.getAsLong());
            return creditBalance;
        } finally {
            lock.unlock();
        }
    }

    public CreditBucketSnapshot snapshot() {
        lock.lock();
        try {
            refill(nanoClock.getAsLong());
            return new CreditBucketSnapshot(
                    creditBalance,
                    config.maxCreditBalance(),
                    baselineTokens,
                    burstTokens,
                    baselineAcceptedCount,
                    burstAcceptedCount,
                    rejectedCount,
                    totalCreditsEarned,
                    totalCreditsSpent
            );
        } finally {
            lock.unlock();
        }
    }

    private void refill(long nowNanos) {
        long elapsedNanos = nowNanos - lastRefillNanos;
        if (elapsedNanos <= 0L) {
            return;
        }
        double elapsedSeconds = elapsedNanos / NANOS_PER_SECOND;

        // 1. Refill baseline tokens; overflow accrues into burst credit balance
        double earnedBaseline = elapsedSeconds * config.baselineRatePerSecond();
        double combined = baselineTokens + earnedBaseline;
        if (combined > config.baselineBurstCapacity()) {
            double overflow = combined - config.baselineBurstCapacity();
            baselineTokens = config.baselineBurstCapacity();
            double previousCredit = creditBalance;
            creditBalance = Math.min(config.maxCreditBalance(), creditBalance + overflow);
            totalCreditsEarned += (creditBalance - previousCredit);
        } else {
            baselineTokens = combined;
        }

        // 2. Refill burst rate cap bucket
        burstTokens = Math.min(
                burstBucketCapacity,
                burstTokens + elapsedSeconds * config.burstRatePerSecond()
        );

        lastRefillNanos = nowNanos;
    }
}

package com.msp.conc.retrybudget;

import java.util.concurrent.atomic.AtomicLong;

/**
 * Token-bucket style Retry Budget guard (inspired by Envoy/Finagle/gRPC retry throttling)
 * that caps retry volume as a fraction of total requests to prevent cascading retry storms.
 */
public final class RetryBudgetGuard {

    private final long maxTokens;
    private final long minRetryQuota;
    private final long depositPerRequest;
    private final long withdrawPerRetry;
    private final AtomicLong tokens;

    public RetryBudgetGuard(long maxTokens, long depositPerRequest, long withdrawPerRetry, long minRetryQuota) {
        if (maxTokens <= 0 || depositPerRequest <= 0 || withdrawPerRetry <= 0 || minRetryQuota < 0) {
            throw new IllegalArgumentException("Invalid retry budget parameters");
        }
        this.maxTokens = maxTokens;
        this.depositPerRequest = depositPerRequest;
        this.withdrawPerRetry = withdrawPerRetry;
        this.minRetryQuota = minRetryQuota;
        this.tokens = new AtomicLong(maxTokens);
    }

    public static RetryBudgetGuard withMaxRetryRatio(double ratio, long burstCapacity) {
        if (ratio <= 0.0 || ratio > 1.0) throw new IllegalArgumentException("ratio must be in (0, 1]");
        long scale = 1000L;
        long withdraw = Math.max(1L, Math.round(scale / ratio));
        return new RetryBudgetGuard(burstCapacity * withdraw, scale, withdraw, 0L);
    }

    public void depositRequest() {
        tokens.updateAndGet(cur -> Math.min(maxTokens, cur + depositPerRequest));
    }

    public boolean tryAcquireRetry() {
        while (true) {
            long cur = tokens.get();
            if (cur - withdrawPerRetry < minRetryQuota) {
                return false;
            }
            if (tokens.compareAndSet(cur, cur - withdrawPerRetry)) {
                return true;
            }
        }
    }

    public long currentTokens() {
        return tokens.get();
    }
}

package com.msp.obs.apdex;

import java.util.Collection;
import java.util.Objects;

/**
 * Thread-safe Apdex (Application Performance Index) satisfaction score calculator.
 * <p>
 * Classification with threshold {@code T} (in milliseconds):
 * <ul>
 *     <li>Satisfied: {@code latency <= T}</li>
 *     <li>Tolerating: {@code T < latency <= 4 * T}</li>
 *     <li>Frustrated: {@code latency > 4 * T} (or explicit error via {@link #recordFrustrated()})</li>
 * </ul>
 * Formula: {@code Apdex = (Satisfied + 0.5 * Tolerating) / Total}.
 */
public final class ApdexCalculator {

    private final double thresholdMs;
    private final double toleratingLimitMs;

    private long satisfiedCount;
    private long toleratingCount;
    private long frustratedCount;

    public ApdexCalculator(double thresholdMs) {
        validateThreshold(thresholdMs);
        this.thresholdMs = thresholdMs;
        this.toleratingLimitMs = 4.0 * thresholdMs;
    }

    public double thresholdMs() {
        return thresholdMs;
    }

    public synchronized ApdexCalculator record(double latencyMs) {
        validateLatency(latencyMs);
        if (latencyMs <= thresholdMs) {
            satisfiedCount++;
        } else if (latencyMs <= toleratingLimitMs) {
            toleratingCount++;
        } else {
            frustratedCount++;
        }
        return this;
    }

    /**
     * Records a failed request (e.g., HTTP 5xx) directly as frustrated regardless of latency.
     */
    public synchronized ApdexCalculator recordFrustrated() {
        frustratedCount++;
        return this;
    }

    public synchronized ApdexCalculator recordAll(Collection<Double> latenciesMs) {
        Objects.requireNonNull(latenciesMs, "latenciesMs must not be null");
        for (Double latency : latenciesMs) {
            if (latency == null) {
                throw new IllegalArgumentException("Latency element must not be null");
            }
            record(latency);
        }
        return this;
    }

    public synchronized ApdexReport snapshot() {
        long total = satisfiedCount + toleratingCount + frustratedCount;
        double score = total == 0 ? 1.0 : (satisfiedCount + 0.5 * toleratingCount) / total;
        return new ApdexReport(
                thresholdMs,
                satisfiedCount,
                toleratingCount,
                frustratedCount,
                total,
                score,
                ApdexRating.fromScore(score)
        );
    }

    public synchronized void reset() {
        satisfiedCount = 0;
        toleratingCount = 0;
        frustratedCount = 0;
    }

    /**
     * Stateless batch calculation helper.
     */
    public static ApdexReport calculate(double thresholdMs, double... latenciesMs) {
        Objects.requireNonNull(latenciesMs, "latenciesMs must not be null");
        ApdexCalculator calculator = new ApdexCalculator(thresholdMs);
        for (double latency : latenciesMs) {
            calculator.record(latency);
        }
        return calculator.snapshot();
    }

    /**
     * Stateless batch calculation helper for collections.
     */
    public static ApdexReport calculate(double thresholdMs, Collection<Double> latenciesMs) {
        ApdexCalculator calculator = new ApdexCalculator(thresholdMs);
        calculator.recordAll(latenciesMs);
        return calculator.snapshot();
    }

    private static void validateThreshold(double thresholdMs) {
        if (!Double.isFinite(thresholdMs) || thresholdMs <= 0.0) {
            throw new IllegalArgumentException("Threshold T must be finite and > 0: " + thresholdMs);
        }
    }

    private static void validateLatency(double latencyMs) {
        if (!Double.isFinite(latencyMs) || latencyMs < 0.0) {
            throw new IllegalArgumentException("Latency must be finite and >= 0: " + latencyMs);
        }
    }
}

package com.msp.conc.aimd;

import java.time.Duration;
import java.util.Objects;

/**
 * Immutable configuration for {@link AimdConcurrencyLimiter}.
 *
 * @param minLimit          minimum concurrency limit (must be &gt;= 1)
 * @param maxLimit          maximum concurrency limit (must be &gt;= minLimit)
 * @param initialLimit      starting concurrency limit (must be within [minLimit, maxLimit])
 * @param backoffRatio      multiplicative decrease factor in (0.0, 1.0), e.g., 0.9 or 0.5
 * @param rttThresholdNanos RTT threshold in nanoseconds above which a request triggers congestion backoff
 * @param additiveIncrement additive increase step on healthy completion (must be &gt;= 1)
 */
public record AimdConfig(
        int minLimit,
        int maxLimit,
        int initialLimit,
        double backoffRatio,
        long rttThresholdNanos,
        int additiveIncrement
) {
    public AimdConfig {
        if (minLimit < 1) {
            throw new IllegalArgumentException("minLimit must be >= 1, got: " + minLimit);
        }
        if (maxLimit < minLimit) {
            throw new IllegalArgumentException("maxLimit (" + maxLimit + ") must be >= minLimit (" + minLimit + ")");
        }
        if (initialLimit < minLimit || initialLimit > maxLimit) {
            throw new IllegalArgumentException(
                    "initialLimit (" + initialLimit + ") must be within [" + minLimit + ", " + maxLimit + "]");
        }
        if (!Double.isFinite(backoffRatio) || backoffRatio <= 0.0 || backoffRatio >= 1.0) {
            throw new IllegalArgumentException("backoffRatio must be in (0.0, 1.0), got: " + backoffRatio);
        }
        if (rttThresholdNanos <= 0L) {
            throw new IllegalArgumentException("rttThresholdNanos must be > 0, got: " + rttThresholdNanos);
        }
        if (additiveIncrement < 1) {
            throw new IllegalArgumentException("additiveIncrement must be >= 1, got: " + additiveIncrement);
        }
    }

    public static AimdConfig of(
            int minLimit,
            int maxLimit,
            int initialLimit,
            double backoffRatio,
            Duration rttThreshold
    ) {
        Objects.requireNonNull(rttThreshold, "rttThreshold must not be null");
        if (rttThreshold.isZero() || rttThreshold.isNegative()) {
            throw new IllegalArgumentException("rttThreshold must be positive, got: " + rttThreshold);
        }
        return new AimdConfig(minLimit, maxLimit, initialLimit, backoffRatio, rttThreshold.toNanos(), 1);
    }

    public static Builder builder() {
        return new Builder();
    }

    public static final class Builder {
        private int minLimit = 1;
        private int maxLimit = 100;
        private int initialLimit = 10;
        private double backoffRatio = 0.9;
        private long rttThresholdNanos = Duration.ofMillis(200).toNanos();
        private int additiveIncrement = 1;

        public Builder minLimit(int minLimit) {
            this.minLimit = minLimit;
            return this;
        }

        public Builder maxLimit(int maxLimit) {
            this.maxLimit = maxLimit;
            return this;
        }

        public Builder initialLimit(int initialLimit) {
            this.initialLimit = initialLimit;
            return this;
        }

        public Builder backoffRatio(double backoffRatio) {
            this.backoffRatio = backoffRatio;
            return this;
        }

        public Builder rttThreshold(Duration rttThreshold) {
            Objects.requireNonNull(rttThreshold, "rttThreshold must not be null");
            if (rttThreshold.isZero() || rttThreshold.isNegative()) {
                throw new IllegalArgumentException("rttThreshold must be positive, got: " + rttThreshold);
            }
            this.rttThresholdNanos = rttThreshold.toNanos();
            return this;
        }

        public Builder additiveIncrement(int additiveIncrement) {
            this.additiveIncrement = additiveIncrement;
            return this;
        }

        public AimdConfig build() {
            return new AimdConfig(
                    minLimit,
                    maxLimit,
                    initialLimit,
                    backoffRatio,
                    rttThresholdNanos,
                    additiveIncrement
            );
        }
    }
}

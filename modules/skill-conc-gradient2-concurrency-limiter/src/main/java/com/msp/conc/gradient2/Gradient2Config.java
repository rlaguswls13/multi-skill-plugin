package com.msp.conc.gradient2;

/**
 * Immutable configuration for {@link Gradient2ConcurrencyLimiter}.
 *
 * @param minLimit       minimum concurrency limit (&gt;= 1)
 * @param maxLimit       maximum concurrency limit (&gt;= minLimit)
 * @param initialLimit   starting concurrency limit within [minLimit, maxLimit]
 * @param shortAlpha     EWMA smoothing factor for short-window RTT in (0.0, 1.0]
 * @param longAlpha      EWMA smoothing factor for long-window RTT in (0.0, shortAlpha]
 * @param smoothing      limit smoothing factor in (0.0, 1.0] controlling update responsiveness
 * @param rttTolerance   tolerance multiplier (&gt;= 1.0) applied to {@code longRtt / shortRtt}
 * @param queueSize      additive probe headroom (&gt;= 1) added when gradient indicates no queueing
 */
public record Gradient2Config(
        int minLimit,
        int maxLimit,
        int initialLimit,
        double shortAlpha,
        double longAlpha,
        double smoothing,
        double rttTolerance,
        int queueSize
) {
    public Gradient2Config {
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
        if (!Double.isFinite(shortAlpha) || shortAlpha <= 0.0 || shortAlpha > 1.0) {
            throw new IllegalArgumentException("shortAlpha must be in (0.0, 1.0], got: " + shortAlpha);
        }
        if (!Double.isFinite(longAlpha) || longAlpha <= 0.0 || longAlpha > shortAlpha) {
            throw new IllegalArgumentException(
                    "longAlpha (" + longAlpha + ") must be in (0.0, shortAlpha (" + shortAlpha + ")]");
        }
        if (!Double.isFinite(smoothing) || smoothing <= 0.0 || smoothing > 1.0) {
            throw new IllegalArgumentException("smoothing must be in (0.0, 1.0], got: " + smoothing);
        }
        if (!Double.isFinite(rttTolerance) || rttTolerance < 1.0) {
            throw new IllegalArgumentException("rttTolerance must be >= 1.0, got: " + rttTolerance);
        }
        if (queueSize < 1) {
            throw new IllegalArgumentException("queueSize must be >= 1, got: " + queueSize);
        }
    }

    public static Gradient2Config of(int minLimit, int maxLimit, int initialLimit) {
        return new Gradient2Config(minLimit, maxLimit, initialLimit, 0.5, 0.05, 0.2, 1.0, 4);
    }

    public static Builder builder() {
        return new Builder();
    }

    public static final class Builder {
        private int minLimit = 1;
        private int maxLimit = 200;
        private int initialLimit = 20;
        private double shortAlpha = 0.5;
        private double longAlpha = 0.05;
        private double smoothing = 0.2;
        private double rttTolerance = 1.0;
        private int queueSize = 4;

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

        public Builder shortAlpha(double shortAlpha) {
            this.shortAlpha = shortAlpha;
            return this;
        }

        public Builder longAlpha(double longAlpha) {
            this.longAlpha = longAlpha;
            return this;
        }

        public Builder smoothing(double smoothing) {
            this.smoothing = smoothing;
            return this;
        }

        public Builder rttTolerance(double rttTolerance) {
            this.rttTolerance = rttTolerance;
            return this;
        }

        public Builder queueSize(int queueSize) {
            this.queueSize = queueSize;
            return this;
        }

        public Gradient2Config build() {
            return new Gradient2Config(
                    minLimit,
                    maxLimit,
                    initialLimit,
                    shortAlpha,
                    longAlpha,
                    smoothing,
                    rttTolerance,
                    queueSize
            );
        }
    }
}

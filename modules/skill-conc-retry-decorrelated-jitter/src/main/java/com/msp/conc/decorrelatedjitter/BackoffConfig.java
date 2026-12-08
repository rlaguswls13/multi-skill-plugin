package com.msp.conc.decorrelatedjitter;

import java.util.Objects;

/**
 * Configuration for {@link DecorrelatedJitterBackoff}.
 *
 * @param baseDelayMillis initial/base delay in milliseconds (must be &gt;= 1)
 * @param maxDelayMillis  maximum delay cap in milliseconds (must be &gt;= baseDelayMillis)
 * @param multiplier      decorrelated growth multiplier (must be &gt; 1.0, standard AWS value is 3.0)
 * @param strategy        jitter algorithm ({@link JitterStrategy#DECORRELATED}, {@link JitterStrategy#FULL}, {@link JitterStrategy#EQUAL})
 */
public record BackoffConfig(
        long baseDelayMillis,
        long maxDelayMillis,
        double multiplier,
        JitterStrategy strategy
) {
    public BackoffConfig {
        if (baseDelayMillis < 1L) {
            throw new IllegalArgumentException("baseDelayMillis must be >= 1, got: " + baseDelayMillis);
        }
        if (maxDelayMillis < baseDelayMillis) {
            throw new IllegalArgumentException(
                    "maxDelayMillis (" + maxDelayMillis + ") must be >= baseDelayMillis (" + baseDelayMillis + ")");
        }
        if (!Double.isFinite(multiplier) || multiplier <= 1.0) {
            throw new IllegalArgumentException("multiplier must be finite and > 1.0, got: " + multiplier);
        }
        Objects.requireNonNull(strategy, "strategy must not be null");
    }

    public static BackoffConfig decorrelated(long baseDelayMillis, long maxDelayMillis) {
        return new BackoffConfig(baseDelayMillis, maxDelayMillis, 3.0, JitterStrategy.DECORRELATED);
    }

    public static BackoffConfig of(long baseDelayMillis, long maxDelayMillis, JitterStrategy strategy) {
        return new BackoffConfig(baseDelayMillis, maxDelayMillis, 3.0, strategy);
    }
}

package com.msp.conc.codel;

import java.time.Duration;
import java.util.Objects;

/**
 * Immutable configuration for {@link CodelQueueDropper}.
 *
 * @param targetDelayNanos acceptable standing queue sojourn time (RFC 8289 TARGET)
 * @param intervalNanos    observation interval before entering dropping state (RFC 8289 INTERVAL)
 * @param maxQueueCapacity hard capacity bound for queued items
 */
public record CodelConfig(
        long targetDelayNanos,
        long intervalNanos,
        int maxQueueCapacity
) {
    public CodelConfig {
        if (targetDelayNanos <= 0L) {
            throw new IllegalArgumentException("targetDelayNanos must be > 0, got: " + targetDelayNanos);
        }
        if (intervalNanos < targetDelayNanos) {
            throw new IllegalArgumentException(
                    "intervalNanos (" + intervalNanos + ") must be >= targetDelayNanos (" + targetDelayNanos + ")");
        }
        if (maxQueueCapacity < 1) {
            throw new IllegalArgumentException("maxQueueCapacity must be >= 1, got: " + maxQueueCapacity);
        }
    }

    public static CodelConfig of(Duration targetDelay, Duration interval, int maxQueueCapacity) {
        Objects.requireNonNull(targetDelay, "targetDelay must not be null");
        Objects.requireNonNull(interval, "interval must not be null");
        if (targetDelay.isZero() || targetDelay.isNegative()) {
            throw new IllegalArgumentException("targetDelay must be positive, got: " + targetDelay);
        }
        if (interval.isZero() || interval.isNegative()) {
            throw new IllegalArgumentException("interval must be positive, got: " + interval);
        }
        return new CodelConfig(targetDelay.toNanos(), interval.toNanos(), maxQueueCapacity);
    }

    public static CodelConfig defaults() {
        return of(Duration.ofMillis(5), Duration.ofMillis(100), 1024);
    }
}

package com.msp.obs.logdedup;

/**
 * Configuration for {@link LogRateLimitDeduplicator}.
 */
public record LogRateLimitConfig(
        long windowMillis,
        int burstLimit,
        int maxTrackedKeys
) {
    public static final int DEFAULT_MAX_TRACKED_KEYS = 10_000;

    public LogRateLimitConfig {
        if (windowMillis <= 0) {
            throw new IllegalArgumentException("windowMillis must be > 0");
        }
        if (burstLimit <= 0) {
            throw new IllegalArgumentException("burstLimit must be > 0");
        }
        if (maxTrackedKeys <= 0) {
            throw new IllegalArgumentException("maxTrackedKeys must be > 0");
        }
    }

    public static LogRateLimitConfig of(long windowMillis, int burstLimit) {
        return new LogRateLimitConfig(windowMillis, burstLimit, DEFAULT_MAX_TRACKED_KEYS);
    }

    public static LogRateLimitConfig of(long windowMillis, int burstLimit, int maxTrackedKeys) {
        return new LogRateLimitConfig(windowMillis, burstLimit, maxTrackedKeys);
    }
}

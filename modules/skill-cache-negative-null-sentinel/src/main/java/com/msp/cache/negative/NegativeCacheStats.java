package com.msp.cache.negative;

/**
 * Immutable metrics snapshot for {@link NegativeSentinelCache}.
 */
public record NegativeCacheStats(
        long positiveHits,
        long negativeHits,
        long misses,
        long originPositiveLoads,
        long originNegativeLoads,
        long evictions,
        long expirations
) {
    /**
     * Returns total cache hits (both positive values and cached negative sentinels).
     */
    public long totalHits() {
        return positiveHits + negativeHits;
    }

    /**
     * Returns overall cache hit ratio in {@code [0.0, 1.0]}.
     */
    public double hitRate() {
        long total = totalHits() + misses;
        return total == 0 ? 0.0 : (double) totalHits() / total;
    }
}

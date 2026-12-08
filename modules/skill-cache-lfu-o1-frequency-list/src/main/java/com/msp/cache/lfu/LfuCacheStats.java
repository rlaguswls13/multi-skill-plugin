package com.msp.cache.lfu;

/**
 * Immutable snapshot of {@link LfuCache} performance metrics.
 */
public record LfuCacheStats(
        long hits,
        long misses,
        long evictions,
        int size,
        long minFrequency
) {
    /**
     * Returns the cache hit ratio in {@code [0.0, 1.0]}, or {@code 0.0} if no lookups occurred.
     */
    public double hitRate() {
        long total = hits + misses;
        return total == 0 ? 0.0 : (double) hits / total;
    }
}

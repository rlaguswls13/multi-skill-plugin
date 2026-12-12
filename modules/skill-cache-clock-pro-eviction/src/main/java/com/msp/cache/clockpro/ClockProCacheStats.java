package com.msp.cache.clockpro;

/**
 * Immutable snapshot of {@link ClockProCache} performance, reference-bit sweeps, and ring occupancy metrics.
 */
public record ClockProCacheStats(
        long hits,
        long misses,
        long evictions,
        long secondChances,
        long promotions,
        long demotions,
        int size,
        int hotSize,
        int coldSize,
        int testSize
) {
    /**
     * Returns the cache hit ratio in {@code [0.0, 1.0]}, or {@code 0.0} if no lookups occurred.
     */
    public double hitRate() {
        long total = hits + misses;
        return total == 0 ? 0.0 : (double) hits / total;
    }

    /**
     * Returns the cache miss ratio in {@code [0.0, 1.0]}, or {@code 0.0} if no lookups occurred.
     */
    public double missRate() {
        long total = hits + misses;
        return total == 0 ? 0.0 : (double) misses / total;
    }
}

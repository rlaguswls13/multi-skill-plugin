package com.msp.cache.wtinylfu;

/**
 * Immutable snapshot of {@link WTinyLfuCache} performance and segment occupancy metrics.
 */
public record WTinyLfuCacheStats(
        long hits,
        long misses,
        long evictions,
        long admissions,
        long rejections,
        long sketchResets,
        int size,
        int windowSize,
        int probationSize,
        int protectedSize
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

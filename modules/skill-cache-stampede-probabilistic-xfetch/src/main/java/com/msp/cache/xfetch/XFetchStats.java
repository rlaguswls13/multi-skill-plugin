package com.msp.cache.xfetch;

/**
 * Immutable metrics snapshot for {@link XFetchCache}.
 */
public record XFetchStats(
        long hits,
        long misses,
        long earlyRecomputations,
        long expiredRecomputations,
        long evictions
) {
    /**
     * Returns cache hit ratio in {@code [0.0, 1.0]}.
     */
    public double hitRate() {
        long total = hits + misses + earlyRecomputations;
        return total == 0 ? 0.0 : (double) hits / total;
    }
}

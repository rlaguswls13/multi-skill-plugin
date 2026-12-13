package com.msp.cache.refreshahead;

/**
 * Immutable metrics snapshot for {@link RefreshAheadCache}.
 */
public record RefreshAheadStats(
        long hits,
        long misses,
        long refreshTriggers,
        long refreshSuccesses,
        long refreshFailures,
        long deduplicatedRefreshes,
        long evictions
) {
    /**
     * Returns cache hit ratio in {@code [0.0, 1.0]}.
     */
    public double hitRate() {
        long total = hits + misses;
        return total == 0 ? 0.0 : (double) hits / total;
    }
}

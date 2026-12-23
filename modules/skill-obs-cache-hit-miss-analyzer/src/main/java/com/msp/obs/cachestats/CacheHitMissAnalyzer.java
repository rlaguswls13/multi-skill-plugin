package com.msp.obs.cachestats;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.LongAdder;

/**
 * Pure Java 21 cache hit/miss/eviction ratio and hot-key skew analyzer.
 */
public final class CacheHitMissAnalyzer {

    public record HotKey(String key, long accessCount) {
    }

    private final LongAdder hits = new LongAdder();
    private final LongAdder misses = new LongAdder();
    private final LongAdder evictions = new LongAdder();
    private final Map<String, LongAdder> keyAccess = new ConcurrentHashMap<>();

    public void recordHit(String key) {
        Objects.requireNonNull(key, "key must not be null");
        hits.increment();
        keyAccess.computeIfAbsent(key, k -> new LongAdder()).increment();
    }

    public void recordMiss(String key) {
        Objects.requireNonNull(key, "key must not be null");
        misses.increment();
        keyAccess.computeIfAbsent(key, k -> new LongAdder()).increment();
    }

    public void recordEviction() {
        evictions.increment();
    }

    public long totalRequests() {
        return hits.sum() + misses.sum();
    }

    public double hitRatio() {
        long total = totalRequests();
        return total == 0 ? 0.0 : (double) hits.sum() / total;
    }

    public double missRatio() {
        long total = totalRequests();
        return total == 0 ? 0.0 : (double) misses.sum() / total;
    }

    public long evictionCount() {
        return evictions.sum();
    }

    public List<HotKey> topHotKeys(int limit) {
        if (limit <= 0) {
            return List.of();
        }
        return keyAccess.entrySet().stream()
                .map(e -> new HotKey(e.getKey(), e.getValue().sum()))
                .sorted(Comparator.comparingLong(HotKey::accessCount).reversed().thenComparing(HotKey::key))
                .limit(limit)
                .toList();
    }

    public double hotKeySkewRatio(int topN) {
        long total = totalRequests();
        if (total == 0) {
            return 0.0;
        }
        long topSum = topHotKeys(topN).stream().mapToLong(HotKey::accessCount).sum();
        return (double) topSum / total;
    }
}

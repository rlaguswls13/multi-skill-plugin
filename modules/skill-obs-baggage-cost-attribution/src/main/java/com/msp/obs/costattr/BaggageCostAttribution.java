package com.msp.obs.costattr;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.DoubleAdder;
import java.util.concurrent.atomic.LongAdder;

/**
 * Per-tenant and per-feature call cost (CPU/duration/units) attribution aggregator.
 */
public final class BaggageCostAttribution {

    public record CostKey(String tenant, String feature) {
    }

    public record CostSummary(String tenant, String feature, long callCount, long totalDurationMicros, double totalCostUnits) {
    }

    private static final class Bucket {
        final LongAdder calls = new LongAdder();
        final LongAdder micros = new LongAdder();
        final DoubleAdder units = new DoubleAdder();
    }

    private final Map<CostKey, Bucket> buckets = new ConcurrentHashMap<>();

    public void record(String tenant, String feature, long durationMicros, double costUnits) {
        Objects.requireNonNull(tenant, "tenant must not be null");
        Objects.requireNonNull(feature, "feature must not be null");
        if (durationMicros < 0 || costUnits < 0) {
            throw new IllegalArgumentException("durationMicros and costUnits must be >= 0");
        }
        Bucket b = buckets.computeIfAbsent(new CostKey(tenant, feature), k -> new Bucket());
        b.calls.increment();
        b.micros.add(durationMicros);
        b.units.add(costUnits);
    }

    public List<CostSummary> topConsumers(int limit) {
        return buckets.entrySet().stream()
                .map(e -> new CostSummary(
                        e.getKey().tenant(), e.getKey().feature(),
                        e.getValue().calls.sum(), e.getValue().micros.sum(), e.getValue().units.sum()))
                .sorted(Comparator.comparingDouble(CostSummary::totalCostUnits).reversed())
                .limit(Math.max(0, limit))
                .toList();
    }

    public double totalCostForTenant(String tenant) {
        return buckets.entrySet().stream()
                .filter(e -> e.getKey().tenant().equals(tenant))
                .mapToDouble(e -> e.getValue().units.sum())
                .sum();
    }
}

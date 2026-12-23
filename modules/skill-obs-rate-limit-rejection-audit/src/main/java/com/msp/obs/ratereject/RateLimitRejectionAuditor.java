package com.msp.obs.ratereject;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.LongAdder;

/**
 * Thread-safe rate-limit rejection auditor aggregating counts by tenant, route, and reason.
 */
public final class RateLimitRejectionAuditor {

    public record RejectionKey(String tenant, String route, String reason) {
    }

    public record RejectionSummary(String tenant, String route, String reason, long count) {
    }

    private final ConcurrentHashMap<RejectionKey, LongAdder> counters = new ConcurrentHashMap<>();
    private final LongAdder total = new LongAdder();

    public void record(String tenant, String route, String reason) {
        Objects.requireNonNull(tenant, "tenant must not be null");
        Objects.requireNonNull(route, "route must not be null");
        Objects.requireNonNull(reason, "reason must not be null");
        counters.computeIfAbsent(new RejectionKey(tenant, route, reason), k -> new LongAdder()).increment();
        total.increment();
    }

    public long totalRejections() {
        return total.sum();
    }

    public List<RejectionSummary> topRejections(int limit) {
        if (limit <= 0) {
            return List.of();
        }
        return counters.entrySet().stream()
                .map(e -> new RejectionSummary(e.getKey().tenant(), e.getKey().route(), e.getKey().reason(), e.getValue().sum()))
                .sorted(Comparator.comparingLong(RejectionSummary::count).reversed()
                        .thenComparing(RejectionSummary::tenant)
                        .thenComparing(RejectionSummary::route))
                .limit(limit)
                .toList();
    }

    public void reset() {
        counters.clear();
        total.reset();
    }
}

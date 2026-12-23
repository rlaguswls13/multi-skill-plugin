package com.msp.obs.featuretel;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.LongAdder;

/**
 * Lightweight feature usage telemetry tracking invocation counts and distinct active users per feature.
 */
public final class FeatureUsageTelemetry {

    public record FeatureStats(String feature, long totalCalls, long uniqueUsers) {
    }

    private static final class Counter {
        final LongAdder calls = new LongAdder();
        final Set<String> users = ConcurrentHashMap.newKeySet();
    }

    private final Map<String, Counter> metrics = new ConcurrentHashMap<>();

    public void recordUsage(String feature, String userId) {
        Objects.requireNonNull(feature, "feature must not be null");
        Counter c = metrics.computeIfAbsent(feature, k -> new Counter());
        c.calls.increment();
        if (userId != null && !userId.isBlank()) {
            c.users.add(userId);
        }
    }

    public FeatureStats statsOf(String feature) {
        Counter c = metrics.get(feature);
        if (c == null) return new FeatureStats(feature, 0L, 0L);
        return new FeatureStats(feature, c.calls.sum(), c.users.size());
    }

    public Map<String, FeatureStats> snapshot() {
        Map<String, FeatureStats> out = new LinkedHashMap<>();
        metrics.forEach((k, v) -> out.put(k, new FeatureStats(k, v.calls.sum(), v.users.size())));
        return Collections.unmodifiableMap(out);
    }
}

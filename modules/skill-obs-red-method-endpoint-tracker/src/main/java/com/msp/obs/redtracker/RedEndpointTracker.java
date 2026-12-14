package com.msp.obs.redtracker;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Per-endpoint RED Method (Rate, Errors, Duration) observability tracker (Pure Java 21).
 */
public final class RedEndpointTracker {

    public record EndpointRedStats(String endpoint, long requestCount, long errorCount,
                                   double errorRate, double averageDurationMs,
                                   double minDurationMs, double maxDurationMs) {
    }

    private static final class Bucket {
        long count;
        long errors;
        double sumMs;
        double minMs = Double.POSITIVE_INFINITY;
        double maxMs = 0.0;
    }

    private final Map<String, Bucket> buckets = new ConcurrentHashMap<>();

    public void record(String endpoint, double durationMs, int httpStatus) {
        record(endpoint, durationMs, httpStatus >= 500);
    }

    public void record(String endpoint, double durationMs, boolean isError) {
        Objects.requireNonNull(endpoint, "endpoint");
        if (durationMs < 0) throw new IllegalArgumentException("durationMs must be >= 0");
        Bucket b = buckets.computeIfAbsent(endpoint, k -> new Bucket());
        synchronized (b) {
            b.count++;
            if (isError) b.errors++;
            b.sumMs += durationMs;
            if (durationMs < b.minMs) b.minMs = durationMs;
            if (durationMs > b.maxMs) b.maxMs = durationMs;
        }
    }

    public EndpointRedStats stats(String endpoint) {
        Bucket b = buckets.get(Objects.requireNonNull(endpoint, "endpoint"));
        if (b == null) {
            return new EndpointRedStats(endpoint, 0, 0, 0.0, 0.0, 0.0, 0.0);
        }
        synchronized (b) {
            return new EndpointRedStats(
                    endpoint, b.count, b.errors,
                    b.count == 0 ? 0.0 : (double) b.errors / b.count,
                    b.count == 0 ? 0.0 : b.sumMs / b.count,
                    b.count == 0 ? 0.0 : b.minMs,
                    b.maxMs
            );
        }
    }

    public Map<String, EndpointRedStats> snapshotAll() {
        Map<String, EndpointRedStats> out = new LinkedHashMap<>();
        buckets.keySet().stream().sorted().forEach(ep -> out.put(ep, stats(ep)));
        return Collections.unmodifiableMap(out);
    }
}

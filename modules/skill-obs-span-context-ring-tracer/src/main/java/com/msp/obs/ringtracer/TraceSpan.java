package com.msp.obs.ringtracer;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Immutable span record stored inside {@link RingSpanTracer}.
 */
public record TraceSpan(
        String traceId,
        String spanId,
        String parentSpanId,
        String name,
        long startEpochMillis,
        long durationMillis,
        boolean error,
        Map<String, String> tags
) {
    public TraceSpan {
        if (traceId == null || traceId.isBlank()) {
            throw new IllegalArgumentException("traceId must not be null or blank");
        }
        if (spanId == null || spanId.isBlank()) {
            throw new IllegalArgumentException("spanId must not be null or blank");
        }
        if (parentSpanId != null && parentSpanId.isBlank()) {
            parentSpanId = null;
        }
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("span name must not be null or blank");
        }
        if (durationMillis < 0) {
            throw new IllegalArgumentException("durationMillis must be >= 0");
        }
        if (tags == null || tags.isEmpty()) {
            tags = Map.of();
        } else {
            Map<String, String> copy = new LinkedHashMap<>();
            for (Map.Entry<String, String> e : tags.entrySet()) {
                if (e.getKey() == null || e.getKey().isBlank()) {
                    throw new IllegalArgumentException("Tag key must not be null or blank");
                }
                copy.put(e.getKey(), e.getValue() == null ? "" : e.getValue());
            }
            tags = Collections.unmodifiableMap(copy);
        }
    }

    public static TraceSpan of(
            String traceId,
            String spanId,
            String parentSpanId,
            String name,
            long startEpochMillis,
            long durationMillis,
            boolean error
    ) {
        return new TraceSpan(traceId, spanId, parentSpanId, name, startEpochMillis, durationMillis, error, Map.of());
    }
}

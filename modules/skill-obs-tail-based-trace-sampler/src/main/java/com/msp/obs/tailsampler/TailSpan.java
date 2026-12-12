package com.msp.obs.tailsampler;

/**
 * Span buffered by {@link TailBasedTraceSampler} prior to trace-level sampling evaluation.
 */
public record TailSpan(
        String traceId,
        String spanId,
        String name,
        long startTimeMs,
        long durationMs,
        boolean error
) {
    public TailSpan {
        if (traceId == null || traceId.isBlank()) {
            throw new IllegalArgumentException("traceId must not be null or blank");
        }
        if (spanId == null || spanId.isBlank()) {
            throw new IllegalArgumentException("spanId must not be null or blank");
        }
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("span name must not be null or blank");
        }
        if (startTimeMs < 0) {
            throw new IllegalArgumentException("startTimeMs must be >= 0");
        }
        if (durationMs < 0) {
            throw new IllegalArgumentException("durationMs must be >= 0");
        }
    }

    public long endTimeMs() {
        return startTimeMs + durationMs;
    }
}

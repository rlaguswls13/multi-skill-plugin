package com.msp.obs.tailsampler;

import java.util.List;
import java.util.Objects;

/**
 * Completed trace evaluation outcome produced by {@link TailBasedTraceSampler#completeTrace(String)}.
 */
public record TailSamplingResult(
        String traceId,
        SamplingDecision decision,
        SamplingReason reason,
        long traceDurationMs,
        boolean hasError,
        List<TailSpan> spans
) {
    public TailSamplingResult {
        if (traceId == null || traceId.isBlank()) {
            throw new IllegalArgumentException("traceId must not be null or blank");
        }
        Objects.requireNonNull(decision, "decision must not be null");
        Objects.requireNonNull(reason, "reason must not be null");
        spans = (spans == null) ? List.of() : List.copyOf(spans);
    }

    public boolean isKept() {
        return decision == SamplingDecision.KEEP;
    }
}

package com.msp.obs.headsampler;

import java.util.Objects;

/**
 * Deterministic head-based sampling evaluation result for a trace ID.
 */
public record HeadSamplingResult(
        String traceId,
        HeadSamplingDecision decision,
        double hashRatio,
        long windowEpochSecond,
        int samplesInWindow
) {
    public HeadSamplingResult {
        if (traceId == null || traceId.isBlank()) {
            throw new IllegalArgumentException("traceId must not be null or blank");
        }
        Objects.requireNonNull(decision, "decision must not be null");
    }

    public boolean isSampled() {
        return decision == HeadSamplingDecision.SAMPLED;
    }
}

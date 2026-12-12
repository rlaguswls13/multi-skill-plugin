package com.msp.obs.tailsampler;

/**
 * Rule that produced a {@link SamplingDecision}.
 */
public enum SamplingReason {
    ERROR_DETECTED,
    LATENCY_THRESHOLD_EXCEEDED,
    PROBABILISTIC_KEEP,
    PROBABILISTIC_DROP
}

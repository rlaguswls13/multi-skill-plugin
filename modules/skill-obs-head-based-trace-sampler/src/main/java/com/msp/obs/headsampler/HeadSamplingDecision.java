package com.msp.obs.headsampler;

/**
 * Head-based trace sampling decision.
 */
public enum HeadSamplingDecision {
    SAMPLED,
    DROPPED_BY_RATIO,
    DROPPED_BY_RATE_LIMIT
}

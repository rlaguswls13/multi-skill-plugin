package com.msp.cloud.featureflag;

/**
 * Detailed outcome of a feature flag evaluation, including the matched rule name
 * and deterministic rollout bucket (or {@code -1.0} if bucketing was not applied).
 */
public record EvaluationResult(
        String flagKey,
        boolean enabled,
        EvaluationReason reason,
        String matchedRule,
        double bucket
) {
}

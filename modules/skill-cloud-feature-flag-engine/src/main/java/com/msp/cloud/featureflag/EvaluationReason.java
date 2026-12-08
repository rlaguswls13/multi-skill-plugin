package com.msp.cloud.featureflag;

/**
 * Reason explaining why a feature flag evaluated to its final boolean value.
 */
public enum EvaluationReason {
    FLAG_NOT_FOUND,
    KILL_SWITCH_DISABLED,
    USER_DENY_LIST,
    TENANT_DENY_LIST,
    USER_ALLOW_LIST,
    TENANT_ALLOW_LIST,
    TARGETING_RULE_MATCH,
    TARGETING_RULE_ROLLOUT_MISS,
    PERCENTAGE_ROLLOUT_MATCH,
    PERCENTAGE_ROLLOUT_MISS,
    DEFAULT
}

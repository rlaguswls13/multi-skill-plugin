package com.msp.val.abac;

/**
 * Final decision outcome returned by {@link AbacPolicyEngine}.
 */
public enum DecisionEffect {
    PERMIT,
    DENY,
    NOT_APPLICABLE
}

package com.msp.val.abac;

/**
 * Policy combining algorithms supported by {@link AbacPolicyEngine}.
 */
public enum CombiningAlgorithm {
    /**
     * Any matching DENY policy overrides all matching PERMIT policies.
     */
    DENY_OVERRIDES,
    /**
     * Any matching PERMIT policy overrides all matching DENY policies.
     */
    PERMIT_OVERRIDES,
    /**
     * The first matching policy in evaluation order determines the final decision.
     */
    FIRST_APPLICABLE
}

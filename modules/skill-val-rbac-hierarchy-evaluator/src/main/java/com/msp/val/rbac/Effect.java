package com.msp.val.rbac;

/**
 * Authorization decision effect produced by {@link RbacHierarchyEvaluator}.
 */
public enum Effect {
    ALLOW,
    DENY,
    NOT_APPLICABLE
}

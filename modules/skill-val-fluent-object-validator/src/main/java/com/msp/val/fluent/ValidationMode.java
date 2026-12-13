package com.msp.val.fluent;

/**
 * Execution mode controlling whether validation stops at the first violation or collects all violations.
 */
public enum ValidationMode {
    COLLECT_ALL,
    FAIL_FAST
}

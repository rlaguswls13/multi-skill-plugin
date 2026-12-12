package com.msp.val.ruleengine;

/**
 * Execution strategy for {@link ForwardChainingRuleEngine}.
 */
public enum ExecutionMode {
    /** Evaluates rules in descending salience order and stops immediately after the first matching rule fires. */
    STOP_ON_FIRST_MATCH,
    /** Repeatedly evaluates rules in descending salience order until facts converge or {@code maxIterations} is reached. */
    MULTI_PASS_CONVERGENCE
}

package com.msp.val.ruleengine;

import java.util.List;
import java.util.Map;

/**
 * Execution audit report returned by {@link ForwardChainingRuleEngine#execute(Map)}.
 */
public record RuleExecutionReport(
        ExecutionMode mode,
        List<String> firedRuleIds,
        int iterations,
        boolean converged,
        boolean maxIterationsReached,
        Map<String, Object> finalFacts
) {
    public RuleExecutionReport {
        firedRuleIds = firedRuleIds == null ? List.of() : List.copyOf(firedRuleIds);
        finalFacts = finalFacts == null ? Map.of() : finalFacts;
    }
}

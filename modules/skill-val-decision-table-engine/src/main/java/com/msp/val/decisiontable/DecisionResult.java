package com.msp.val.decisiontable;

import java.util.List;
import java.util.Map;

/**
 * Outcome of evaluating a {@link DecisionTableEngine} against an input map.
 */
public record DecisionResult(
        HitPolicy hitPolicy,
        boolean matched,
        List<String> matchedRuleIds,
        Map<String, Object> output,
        List<Map<String, Object>> collectedOutputs
) {
    public DecisionResult {
        matchedRuleIds = matchedRuleIds == null ? List.of() : List.copyOf(matchedRuleIds);
        output = output == null ? Map.of() : output;
        collectedOutputs = collectedOutputs == null ? List.of() : List.copyOf(collectedOutputs);
    }
}

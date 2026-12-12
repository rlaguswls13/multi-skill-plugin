package com.msp.val.decisiontable;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * A single row in a DMN-style decision table.
 */
public record DecisionRule(
        String ruleId,
        int priority,
        Map<String, ColumnPredicate> conditions,
        Map<String, Object> outputs
) {
    public DecisionRule {
        if (ruleId == null || ruleId.isBlank()) {
            throw new IllegalArgumentException("ruleId must not be null or blank");
        }
        if (conditions == null) {
            throw new IllegalArgumentException("conditions must not be null");
        }
        if (outputs == null) {
            throw new IllegalArgumentException("outputs must not be null");
        }
        ruleId = ruleId.trim();
        conditions = Collections.unmodifiableMap(new LinkedHashMap<>(conditions));
        outputs = Collections.unmodifiableMap(new LinkedHashMap<>(outputs));
    }

    public boolean matches(Map<String, Object> inputs) {
        for (Map.Entry<String, ColumnPredicate> entry : conditions.entrySet()) {
            Object actualValue = inputs.get(entry.getKey());
            if (!entry.getValue().matches(actualValue)) {
                return false;
            }
        }
        return true;
    }
}

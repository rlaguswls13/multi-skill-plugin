package com.msp.cloud.featureflag;

import java.util.List;
import java.util.Objects;

/**
 * Attribute-based targeting rule. All conditions must match (logical AND)
 * for the rule to apply.
 */
public record TargetingRule(
        String name,
        List<AttributeCondition> conditions,
        boolean serveValue,
        double rolloutPercentage
) {

    public TargetingRule {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("rule name must not be null or blank");
        }
        Objects.requireNonNull(conditions, "conditions must not be null");
        if (conditions.isEmpty()) {
            throw new IllegalArgumentException("targeting rule must have at least one condition");
        }
        if (Double.isNaN(rolloutPercentage) || rolloutPercentage < 0.0 || rolloutPercentage > 100.0) {
            throw new IllegalArgumentException("rolloutPercentage must be in [0.0, 100.0], got: " + rolloutPercentage);
        }
        conditions = List.copyOf(conditions);
    }

    public static TargetingRule allowWhen(String name, List<AttributeCondition> conditions) {
        return new TargetingRule(name, conditions, true, 100.0);
    }

    public static TargetingRule denyWhen(String name, List<AttributeCondition> conditions) {
        return new TargetingRule(name, conditions, false, 100.0);
    }

    public static TargetingRule rolloutWhen(String name, List<AttributeCondition> conditions, double rolloutPercentage) {
        return new TargetingRule(name, conditions, true, rolloutPercentage);
    }

    public boolean matches(EvaluationContext context) {
        for (AttributeCondition condition : conditions) {
            if (!condition.matches(context)) {
                return false;
            }
        }
        return true;
    }
}

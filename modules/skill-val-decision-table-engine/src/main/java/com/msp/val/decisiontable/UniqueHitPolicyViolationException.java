package com.msp.val.decisiontable;

import java.util.List;

/**
 * Thrown when a decision table with {@link HitPolicy#UNIQUE} matches more than one rule.
 */
public final class UniqueHitPolicyViolationException extends IllegalStateException {

    private final List<String> matchedRuleIds;

    public UniqueHitPolicyViolationException(List<String> matchedRuleIds) {
        super("UNIQUE hit policy violated: multiple rules matched " + matchedRuleIds);
        this.matchedRuleIds = List.copyOf(matchedRuleIds);
    }

    public List<String> matchedRuleIds() {
        return matchedRuleIds;
    }
}

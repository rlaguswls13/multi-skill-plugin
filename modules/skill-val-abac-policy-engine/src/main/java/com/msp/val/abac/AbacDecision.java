package com.msp.val.abac;

import java.util.List;

/**
 * Policy Decision Point (PDP) evaluation result containing final effect, deciding policy,
 * all matched policy IDs, and a human-readable explanation.
 */
public record AbacDecision(
        DecisionEffect effect,
        String decidingPolicyId,
        List<String> matchedPolicyIds,
        String reason
) {
    public AbacDecision {
        matchedPolicyIds = matchedPolicyIds == null ? List.of() : List.copyOf(matchedPolicyIds);
    }

    public boolean isPermitted() {
        return effect == DecisionEffect.PERMIT;
    }
}

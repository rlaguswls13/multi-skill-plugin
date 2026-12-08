package com.msp.val.abac;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Pure Java 21 Attribute-Based Access Control (ABAC) Policy Decision Point (PDP).
 * Evaluates subject, resource, action, and environment attribute predicates using
 * {@link CombiningAlgorithm#DENY_OVERRIDES}, {@link CombiningAlgorithm#PERMIT_OVERRIDES},
 * or {@link CombiningAlgorithm#FIRST_APPLICABLE}.
 */
public final class AbacPolicyEngine {

    private final CombiningAlgorithm combiningAlgorithm;
    private final List<AbacPolicy> policies;

    public AbacPolicyEngine(CombiningAlgorithm combiningAlgorithm, List<AbacPolicy> policies) {
        if (combiningAlgorithm == null) {
            throw new IllegalArgumentException("Combining algorithm must not be null");
        }
        if (policies == null) {
            throw new IllegalArgumentException("Policies list must not be null");
        }
        Set<String> seenIds = new HashSet<>();
        for (AbacPolicy policy : policies) {
            if (policy == null) {
                throw new IllegalArgumentException("Policy must not be null");
            }
            if (!seenIds.add(policy.id())) {
                throw new IllegalArgumentException("Duplicate policy id: " + policy.id());
            }
        }
        this.combiningAlgorithm = combiningAlgorithm;
        this.policies = List.copyOf(policies);
    }

    public CombiningAlgorithm combiningAlgorithm() {
        return combiningAlgorithm;
    }

    public List<AbacPolicy> policies() {
        return policies;
    }

    public AbacDecision evaluate(AbacRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("ABAC request must not be null");
        }

        List<String> allMatchedIds = new ArrayList<>();
        AbacPolicy firstPermit = null;
        AbacPolicy firstDeny = null;
        AbacPolicy firstApplicable = null;

        for (AbacPolicy policy : policies) {
            if (policy.condition().test(request)) {
                allMatchedIds.add(policy.id());
                if (firstApplicable == null) {
                    firstApplicable = policy;
                }
                if (policy.effect() == PolicyEffect.PERMIT && firstPermit == null) {
                    firstPermit = policy;
                } else if (policy.effect() == PolicyEffect.DENY && firstDeny == null) {
                    firstDeny = policy;
                }
            }
        }

        if (allMatchedIds.isEmpty()) {
            return new AbacDecision(
                    DecisionEffect.NOT_APPLICABLE,
                    null,
                    List.of(),
                    "No policy matched the request attributes");
        }

        return switch (combiningAlgorithm) {
            case DENY_OVERRIDES -> {
                if (firstDeny != null) {
                    yield decisionFor(DecisionEffect.DENY, firstDeny, allMatchedIds, "DENY_OVERRIDES");
                }
                yield decisionFor(DecisionEffect.PERMIT, firstPermit, allMatchedIds, "DENY_OVERRIDES");
            }
            case PERMIT_OVERRIDES -> {
                if (firstPermit != null) {
                    yield decisionFor(DecisionEffect.PERMIT, firstPermit, allMatchedIds, "PERMIT_OVERRIDES");
                }
                yield decisionFor(DecisionEffect.DENY, firstDeny, allMatchedIds, "PERMIT_OVERRIDES");
            }
            case FIRST_APPLICABLE -> decisionFor(
                    firstApplicable.effect() == PolicyEffect.PERMIT ? DecisionEffect.PERMIT : DecisionEffect.DENY,
                    firstApplicable,
                    allMatchedIds,
                    "FIRST_APPLICABLE");
        };
    }

    private static AbacDecision decisionFor(
            DecisionEffect effect,
            AbacPolicy deciding,
            List<String> matchedIds,
            String algorithm) {
        String detail = deciding.description().isEmpty() ? "" : " (" + deciding.description() + ")";
        String reason = effect + " by policy '" + deciding.id() + "'" + detail + " via " + algorithm;
        return new AbacDecision(effect, deciding.id(), matchedIds, reason);
    }
}

package com.msp.val.decisiontable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Immutable DMN-style Decision Table engine supporting {@link HitPolicy#FIRST},
 * {@link HitPolicy#UNIQUE}, {@link HitPolicy#PRIORITY}, and {@link HitPolicy#COLLECT}.
 */
public final class DecisionTableEngine {

    private final HitPolicy hitPolicy;
    private final List<DecisionRule> rules;

    public DecisionTableEngine(HitPolicy hitPolicy, List<DecisionRule> rules) {
        if (hitPolicy == null) {
            throw new IllegalArgumentException("hitPolicy must not be null");
        }
        if (rules == null) {
            throw new IllegalArgumentException("rules must not be null");
        }
        Set<String> seenIds = new HashSet<>();
        for (DecisionRule rule : rules) {
            if (rule == null) {
                throw new IllegalArgumentException("rule must not be null");
            }
            if (!seenIds.add(rule.ruleId())) {
                throw new IllegalArgumentException("Duplicate ruleId: " + rule.ruleId());
            }
        }
        this.hitPolicy = hitPolicy;
        this.rules = List.copyOf(rules);
    }

    public static Builder builder(HitPolicy hitPolicy) {
        return new Builder(hitPolicy);
    }

    public HitPolicy hitPolicy() {
        return hitPolicy;
    }

    public List<DecisionRule> rules() {
        return rules;
    }

    public DecisionResult evaluate(Map<String, Object> inputs) {
        if (inputs == null) {
            throw new IllegalArgumentException("inputs must not be null");
        }

        if (hitPolicy == HitPolicy.FIRST) {
            for (DecisionRule rule : rules) {
                if (rule.matches(inputs)) {
                    return new DecisionResult(
                            hitPolicy,
                            true,
                            List.of(rule.ruleId()),
                            rule.outputs(),
                            List.of(rule.outputs()));
                }
            }
            return unmatched();
        }

        List<DecisionRule> matched = new ArrayList<>();
        for (DecisionRule rule : rules) {
            if (rule.matches(inputs)) {
                matched.add(rule);
            }
        }

        if (matched.isEmpty()) {
            return unmatched();
        }

        return switch (hitPolicy) {
            case UNIQUE -> {
                if (matched.size() > 1) {
                    throw new UniqueHitPolicyViolationException(
                            matched.stream().map(DecisionRule::ruleId).toList());
                }
                DecisionRule winner = matched.get(0);
                yield new DecisionResult(
                        hitPolicy,
                        true,
                        List.of(winner.ruleId()),
                        winner.outputs(),
                        List.of(winner.outputs()));
            }
            case PRIORITY -> {
                // Highest priority wins; definition order breaks ties.
                DecisionRule best = matched.get(0);
                for (int i = 1; i < matched.size(); i++) {
                    if (matched.get(i).priority() > best.priority()) {
                        best = matched.get(i);
                    }
                }
                yield new DecisionResult(
                        hitPolicy,
                        true,
                        List.of(best.ruleId()),
                        best.outputs(),
                        List.of(best.outputs()));
            }
            case COLLECT -> {
                List<String> ids = matched.stream().map(DecisionRule::ruleId).toList();
                List<Map<String, Object>> outputs = matched.stream().map(DecisionRule::outputs).toList();
                yield new DecisionResult(
                        hitPolicy,
                        true,
                        ids,
                        outputs.get(0),
                        outputs);
            }
            case FIRST -> throw new AssertionError("Handled above");
        };
    }

    private DecisionResult unmatched() {
        return new DecisionResult(hitPolicy, false, List.of(), Map.of(), List.of());
    }

    public static final class Builder {
        private final HitPolicy hitPolicy;
        private final List<DecisionRule> rules = new ArrayList<>();

        private Builder(HitPolicy hitPolicy) {
            if (hitPolicy == null) {
                throw new IllegalArgumentException("hitPolicy must not be null");
            }
            this.hitPolicy = hitPolicy;
        }

        public Builder rule(DecisionRule rule) {
            rules.add(rule);
            return this;
        }

        public Builder rule(
                String ruleId,
                Map<String, ColumnPredicate> conditions,
                Map<String, Object> outputs) {
            return rule(new DecisionRule(ruleId, 0, conditions, outputs));
        }

        public Builder rule(
                String ruleId,
                int priority,
                Map<String, ColumnPredicate> conditions,
                Map<String, Object> outputs) {
            return rule(new DecisionRule(ruleId, priority, conditions, outputs));
        }

        public DecisionTableEngine build() {
            return new DecisionTableEngine(hitPolicy, rules);
        }
    }
}

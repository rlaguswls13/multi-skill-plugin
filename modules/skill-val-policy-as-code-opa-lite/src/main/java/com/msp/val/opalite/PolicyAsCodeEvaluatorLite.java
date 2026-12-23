package com.msp.val.opalite;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Pure Java 21 OPA-style Policy-as-Code evaluator (explicit DENY overrides ALLOW, default deny).
 */
public final class PolicyAsCodeEvaluatorLite {

    public enum Effect {
        ALLOW, DENY
    }

    public record Rule(String id, Effect effect, String action, String resourcePrefix,
                       Map<String, String> requiredAttrs) {
        public Rule {
            Objects.requireNonNull(id, "id must not be null");
            Objects.requireNonNull(effect, "effect must not be null");
            Objects.requireNonNull(action, "action must not be null");
            Objects.requireNonNull(resourcePrefix, "resourcePrefix must not be null");
            requiredAttrs = Map.copyOf(requiredAttrs);
        }

        boolean matches(String reqAction, String reqResource, Map<String, String> attrs) {
            if (!"*".equals(action) && !action.equals(reqAction)) return false;
            if (!reqResource.startsWith(resourcePrefix)) return false;
            for (var e : requiredAttrs.entrySet()) {
                if (!Objects.equals(attrs.get(e.getKey()), e.getValue())) return false;
            }
            return true;
        }
    }

    public record Decision(boolean allowed, String matchedRuleId, String reason) {
    }

    private final List<Rule> rules = new ArrayList<>();

    public PolicyAsCodeEvaluatorLite addRule(Rule rule) {
        rules.add(Objects.requireNonNull(rule, "rule must not be null"));
        return this;
    }

    public Decision evaluate(String action, String resource, Map<String, String> attrs) {
        Objects.requireNonNull(action, "action must not be null");
        Objects.requireNonNull(resource, "resource must not be null");
        Objects.requireNonNull(attrs, "attrs must not be null");
        String allowRule = null;
        for (Rule r : rules) {
            if (r.matches(action, resource, attrs)) {
                if (r.effect() == Effect.DENY) {
                    return new Decision(false, r.id(), "EXPLICIT_DENY");
                }
                if (allowRule == null) {
                    allowRule = r.id();
                }
            }
        }
        return allowRule != null
                ? new Decision(true, allowRule, "EXPLICIT_ALLOW")
                : new Decision(false, null, "DEFAULT_DENY");
    }
}

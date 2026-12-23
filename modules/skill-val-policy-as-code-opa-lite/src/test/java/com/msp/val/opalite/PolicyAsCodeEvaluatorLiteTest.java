package com.msp.val.opalite;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PolicyAsCodeEvaluatorLiteTest {

    @Test
    void denyOverridesAllow() {
        var opa = new PolicyAsCodeEvaluatorLite()
                .addRule(new PolicyAsCodeEvaluatorLite.Rule("allow-docs", PolicyAsCodeEvaluatorLite.Effect.ALLOW,
                        "READ", "/docs/", Map.of("role", "user")))
                .addRule(new PolicyAsCodeEvaluatorLite.Rule("deny-secret", PolicyAsCodeEvaluatorLite.Effect.DENY,
                        "*", "/docs/secret/", Map.of()));
        assertTrue(opa.evaluate("READ", "/docs/public/a", Map.of("role", "user")).allowed());
        var denied = opa.evaluate("READ", "/docs/secret/x", Map.of("role", "user"));
        assertFalse(denied.allowed());
        assertEquals("deny-secret", denied.matchedRuleId());
    }

    @Test
    void defaultsToDenyWhenNoRuleMatches() {
        var d = new PolicyAsCodeEvaluatorLite().evaluate("WRITE", "/x", Map.of());
        assertFalse(d.allowed());
        assertEquals("DEFAULT_DENY", d.reason());
    }

    @Test
    void checksRequiredAttributes() {
        var opa = new PolicyAsCodeEvaluatorLite()
                .addRule(new PolicyAsCodeEvaluatorLite.Rule("r1", PolicyAsCodeEvaluatorLite.Effect.ALLOW,
                        "DELETE", "/items/", Map.of("env", "staging")));
        assertTrue(opa.evaluate("DELETE", "/items/1", Map.of("env", "staging")).allowed());
        assertFalse(opa.evaluate("DELETE", "/items/1", Map.of("env", "prod")).allowed());
    }
}

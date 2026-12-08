package com.msp.val.abac;

import org.junit.jupiter.api.Test;

import java.util.List;

import static com.msp.val.abac.AbacPredicates.*;
import static org.junit.jupiter.api.Assertions.*;

class AbacPolicyEngineTest {

    @Test
    void denyOverridesPrefersDenyWhenBothMatch() {
        List<AbacPolicy> policies = List.of(
                AbacPolicy.permit("p-dept-read", "Same department read access",
                        subjectResourceMatch("department", "department").and(actionEquals("name", "read"))),
                AbacPolicy.deny("p-block-offhours", "Deny confidential access outside business hours",
                        resourceEquals("classification", "CONFIDENTIAL")
                                .and(envNumberBetween("hour", 9, 18).negate()))
        );

        AbacPolicyEngine engine = new AbacPolicyEngine(CombiningAlgorithm.DENY_OVERRIDES, policies);
        AbacRequest request = AbacRequest.builder()
                .subject("department", "finance")
                .resource("department", "finance")
                .resource("classification", "CONFIDENTIAL")
                .action("name", "read")
                .environment("hour", 23)
                .build();

        AbacDecision decision = engine.evaluate(request);
        assertEquals(DecisionEffect.DENY, decision.effect());
        assertFalse(decision.isPermitted());
        assertEquals("p-block-offhours", decision.decidingPolicyId());
        assertEquals(List.of("p-dept-read", "p-block-offhours"), decision.matchedPolicyIds());
        assertTrue(decision.reason().contains("DENY_OVERRIDES"));
    }

    @Test
    void permitOverridesPrefersPermitWhenBothMatch() {
        List<AbacPolicy> policies = List.of(
                AbacPolicy.deny("p-default-deny", "Deny external IP",
                        envEquals("network", "EXTERNAL")),
                AbacPolicy.permit("p-breakglass", "Allow break-glass incident responder",
                        subjectEquals("role", "incident_commander").and(envEquals("mfaVerified", true)))
        );

        AbacPolicyEngine engine = new AbacPolicyEngine(CombiningAlgorithm.PERMIT_OVERRIDES, policies);
        AbacRequest request = AbacRequest.builder()
                .subject("role", "incident_commander")
                .environment("network", "EXTERNAL")
                .environment("mfaVerified", true)
                .build();

        AbacDecision decision = engine.evaluate(request);
        assertEquals(DecisionEffect.PERMIT, decision.effect());
        assertTrue(decision.isPermitted());
        assertEquals("p-breakglass", decision.decidingPolicyId());
        assertEquals(List.of("p-default-deny", "p-breakglass"), decision.matchedPolicyIds());
    }

    @Test
    void multiAttributePermitAcrossAllFourCategories() {
        AbacPolicy policy = AbacPolicy.permit(
                "p-payroll-approve",
                "Payroll manager with clearance >= 3 during office hours",
                subjectEquals("department", "payroll")
                        .and(subjectNumberAtLeast("clearance", 3))
                        .and(resourceEquals("type", "salary_batch"))
                        .and(actionEquals("op", "approve"))
                        .and(envNumberBetween("hour", 9, 18)));

        AbacPolicyEngine engine = new AbacPolicyEngine(CombiningAlgorithm.DENY_OVERRIDES, List.of(policy));
        AbacRequest request = AbacRequest.builder()
                .subject("department", "payroll")
                .subject("clearance", 4)
                .resource("type", "salary_batch")
                .action("op", "approve")
                .environment("hour", 14)
                .build();

        AbacDecision decision = engine.evaluate(request);
        assertTrue(decision.isPermitted());
        assertEquals("p-payroll-approve", decision.decidingPolicyId());
    }

    @Test
    void returnsNotApplicableWhenNoPolicyMatches() {
        AbacPolicyEngine engine = new AbacPolicyEngine(
                CombiningAlgorithm.DENY_OVERRIDES,
                List.of(AbacPolicy.permit("p-admin", "Admin only", subjectIn("role", List.of("admin")))));

        AbacRequest request = AbacRequest.builder()
                .subject("role", "guest")
                .action("op", "delete")
                .build();

        AbacDecision decision = engine.evaluate(request);
        assertEquals(DecisionEffect.NOT_APPLICABLE, decision.effect());
        assertFalse(decision.isPermitted());
        assertNull(decision.decidingPolicyId());
        assertTrue(decision.matchedPolicyIds().isEmpty());
    }

    @Test
    void firstApplicableUsesFirstMatchingPolicyInOrder() {
        List<AbacPolicy> policies = List.of(
                AbacPolicy.permit("p-first", "Allow read", actionEquals("op", "read")),
                AbacPolicy.deny("p-second", "Deny all", req -> true)
        );
        AbacPolicyEngine engine = new AbacPolicyEngine(CombiningAlgorithm.FIRST_APPLICABLE, policies);

        AbacDecision decision = engine.evaluate(AbacRequest.builder().action("op", "read").build());
        assertTrue(decision.isPermitted());
        assertEquals("p-first", decision.decidingPolicyId());
    }

    @Test
    void validatesNullAndDuplicateInputs() {
        assertThrows(IllegalArgumentException.class, () -> new AbacPolicyEngine(null, List.of()));
        assertThrows(IllegalArgumentException.class, () -> new AbacPolicyEngine(CombiningAlgorithm.DENY_OVERRIDES, null));

        AbacPolicy dup1 = AbacPolicy.permit("dup", "one", req -> true);
        AbacPolicy dup2 = AbacPolicy.deny("dup", "two", req -> true);
        assertThrows(IllegalArgumentException.class,
                () -> new AbacPolicyEngine(CombiningAlgorithm.DENY_OVERRIDES, List.of(dup1, dup2)));

        AbacPolicyEngine engine = new AbacPolicyEngine(CombiningAlgorithm.DENY_OVERRIDES, List.of(dup1));
        assertThrows(IllegalArgumentException.class, () -> engine.evaluate(null));
        assertThrows(IllegalArgumentException.class, () -> AbacPolicy.permit(" ", "blank", req -> true));
    }
}

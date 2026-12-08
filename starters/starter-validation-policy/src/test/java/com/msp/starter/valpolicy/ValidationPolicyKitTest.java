package com.msp.starter.valpolicy;

import com.msp.val.abac.AbacDecision;
import com.msp.val.abac.AbacPolicy;
import com.msp.val.abac.AbacPolicyEngine;
import com.msp.val.abac.AbacPredicates;
import com.msp.val.abac.AbacRequest;
import com.msp.val.abac.CombiningAlgorithm;
import com.msp.val.abac.DecisionEffect;
import com.msp.val.crlfguard.CrlfInjectionException;
import com.msp.val.maskpolicy.DataMaskingPolicyEngine;
import com.msp.val.maskpolicy.MaskingRule;
import com.msp.val.maskpolicy.MaskingStrategy;
import com.msp.val.rbac.Effect;
import com.msp.val.rbac.RbacDecision;
import com.msp.val.rbac.RbacHierarchyEvaluator;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class ValidationPolicyKitTest {

    @Test
    void rbacFacadeEvaluatesInheritanceWildcardsAndExplicitDeny() {
        RbacHierarchyEvaluator rbac = ValidationPolicyKit.rbacBuilder()
                .addRole("viewer", List.of(), List.of("orders:read"))
                .addRole("manager", List.of("viewer"), List.of("orders:*"), List.of("orders:purge"))
                .build();

        assertTrue(ValidationPolicyKit.isRbacAllowed(rbac, List.of("manager"), "orders:refund"));
        RbacDecision denied = ValidationPolicyKit.evaluateRbac(rbac, List.of("manager"), "orders:purge");
        assertEquals(Effect.DENY, denied.effect());
        assertEquals(2, ValidationPolicyKit.resolveEffectivePermissions(rbac, List.of("manager")).roles().size());
    }

    @Test
    void abacFacadeEvaluatesDenyOverridesPolicyDecisionPoint() {
        AbacPolicyEngine pdp = ValidationPolicyKit.abacEngine(
                CombiningAlgorithm.DENY_OVERRIDES,
                List.of(
                        AbacPolicy.permit("p-owner", "Resource owner permit",
                                AbacPredicates.subjectResourceMatch("userId", "ownerId")),
                        AbacPolicy.deny("p-suspended", "Block suspended account",
                                AbacPredicates.subjectEquals("status", "SUSPENDED"))
                ));

        AbacRequest request = ValidationPolicyKit.abacRequest()
                .subject("userId", "u-42")
                .subject("status", "SUSPENDED")
                .resource("ownerId", "u-42")
                .action("op", "update")
                .build();

        AbacDecision decision = ValidationPolicyKit.evaluateAbac(pdp, request);
        assertEquals(DecisionEffect.DENY, decision.effect());
        assertEquals("p-suspended", decision.decidingPolicyId());
    }

    @Test
    void semVerRangeFacadeMatchesAndSelectsMaxSatisfying() {
        assertTrue(ValidationPolicyKit.satisfiesSemVer("1.4.2", "^1.2.0"));
        assertFalse(ValidationPolicyKit.satisfiesSemVer("2.0.0", "^1.2.0"));

        Optional<String> best = ValidationPolicyKit.maxSatisfyingSemVer(
                List.of("1.2.1", "1.3.0", "2.0.5", "2.4.1", "3.0.0"),
                "~1.2.0 || ^2.0.0");
        assertEquals(Optional.of("2.4.1"), best);
        assertEquals(2, ValidationPolicyKit.parseSemVer(best.orElseThrow()).major());
    }

    @Test
    void dataMaskingFacadeMasksNestedCustomerPayload() {
        DataMaskingPolicyEngine masking = ValidationPolicyKit.maskingBuilder()
                .rule("customer.email", MaskingStrategy.EMAIL_MASK)
                .rule("customer.phone", MaskingStrategy.PHONE_MASK)
                .rule(MaskingRule.partialKeepEnds("customer.card", 4, 4))
                .rule("secretKey", MaskingStrategy.REDACT)
                .build();

        Map<String, Object> payload = Map.of(
                "customer", Map.of(
                        "email", "jdoe@acme.com",
                        "phone", "010-2222-8888",
                        "card", "4532-1111-2222-9999"
                ),
                "secretKey", "sk_live_abc123"
        );

        Map<String, Object> masked = ValidationPolicyKit.maskData(masking, payload);
        @SuppressWarnings("unchecked")
        Map<String, Object> customer = (Map<String, Object>) masked.get("customer");
        assertEquals("j***@acme.com", customer.get("email"));
        assertEquals("010-****-8888", customer.get("phone"));
        assertEquals("4532***********9999", customer.get("card"));
        assertEquals("[REDACTED]", masked.get("secretKey"));
    }

    @Test
    void crlfGuardFacadeBlocksAndSanitizesHeaderInjection() {
        String malicious = "/dashboard%0d%0aSet-Cookie: session=evil";
        assertFalse(ValidationPolicyKit.isHeaderSafe(malicious));
        assertEquals(2, ValidationPolicyKit.inspectHeader(malicious).findings().size());
        assertThrows(CrlfInjectionException.class,
                () -> ValidationPolicyKit.requireSafeHeader("Location", malicious));

        String clean = ValidationPolicyKit.sanitizeHeader(malicious);
        assertTrue(ValidationPolicyKit.isHeaderSafe(clean));
        assertEquals(clean, ValidationPolicyKit.requireSafeHeader("Location", clean));
    }

    @Test
    void endToEndApiGatewaySecurityPipeline() {
        // 1. Verify incoming headers against CRLF splitting
        Map<String, String> headers = ValidationPolicyKit.validateHeaders(Map.of(
                "X-Client-Version", "2.3.1",
                "X-Tenant-Id", "acme"
        ));

        // 2. Enforce minimum compatible client version via SemVer range
        assertTrue(ValidationPolicyKit.satisfiesSemVer(headers.get("X-Client-Version"), "^2.1.0"));

        // 3. Enforce RBAC + ABAC dual authorization
        RbacHierarchyEvaluator rbac = ValidationPolicyKit.rbacBuilder()
                .addRole("analyst", List.of(), List.of("reports:read"))
                .build();
        assertTrue(ValidationPolicyKit.isRbacAllowed(rbac, List.of("analyst"), "reports:read"));

        AbacPolicyEngine abac = ValidationPolicyKit.abacEngine(
                CombiningAlgorithm.DENY_OVERRIDES,
                List.of(AbacPolicy.permit("p-tenant", "Same tenant access",
                        AbacPredicates.subjectResourceMatch("tenant", "tenant"))));
        AbacDecision abacDecision = ValidationPolicyKit.evaluateAbac(abac, ValidationPolicyKit.abacRequest()
                .subject("tenant", headers.get("X-Tenant-Id"))
                .resource("tenant", "acme")
                .build());
        assertTrue(abacDecision.isPermitted());

        // 4. Mask PII before returning/logging response payload
        DataMaskingPolicyEngine masker = ValidationPolicyKit.maskingEngine(List.of(
                MaskingRule.of("email", MaskingStrategy.EMAIL_MASK),
                MaskingRule.of("ssn", MaskingStrategy.SHA256_HASH)
        ));
        Map<String, Object> safeResponse = ValidationPolicyKit.maskData(masker, Map.of(
                "email", "ceo@acme.com",
                "ssn", "123-45-6789"
        ));
        assertEquals("c***@acme.com", safeResponse.get("email"));
        assertEquals(64, ((String) safeResponse.get("ssn")).length());
    }
}

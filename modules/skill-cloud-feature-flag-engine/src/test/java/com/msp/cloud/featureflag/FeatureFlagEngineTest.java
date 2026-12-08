package com.msp.cloud.featureflag;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class FeatureFlagEngineTest {

    @Test
    void killSwitchOverridesAllowListAndRollout() {
        FeatureFlagEngine engine = new FeatureFlagEngine();
        engine.register(FeatureFlag.builder("checkout-v2")
                .enabled(false)
                .allowUser("alice")
                .rolloutPercentage(100.0)
                .build());

        EvaluationResult res = engine.evaluate("checkout-v2", EvaluationContext.ofUser("alice"));
        assertFalse(res.enabled());
        assertEquals(EvaluationReason.KILL_SWITCH_DISABLED, res.reason());
    }

    @Test
    void denyListTakesPrecedenceOverAllowList() {
        FeatureFlagEngine engine = new FeatureFlagEngine();
        engine.register(FeatureFlag.builder("beta-ai")
                .allowUser("bob")
                .denyUser("bob")
                .allowTenant("acme")
                .denyTenant("blocked-corp")
                .build());

        EvaluationResult userRes = engine.evaluate("beta-ai", EvaluationContext.ofUserAndTenant("bob", "acme"));
        assertFalse(userRes.enabled());
        assertEquals(EvaluationReason.USER_DENY_LIST, userRes.reason());

        EvaluationResult tenantDeny = engine.evaluate("beta-ai", EvaluationContext.ofUserAndTenant("charlie", "blocked-corp"));
        assertFalse(tenantDeny.enabled());
        assertEquals(EvaluationReason.TENANT_DENY_LIST, tenantDeny.reason());

        EvaluationResult tenantAllow = engine.evaluate("beta-ai", EvaluationContext.ofUserAndTenant("charlie", "acme"));
        assertTrue(tenantAllow.enabled());
        assertEquals(EvaluationReason.TENANT_ALLOW_LIST, tenantAllow.reason());
    }

    @Test
    void attributeTargetingRulesEvaluateInOrder() {
        FeatureFlagEngine engine = new FeatureFlagEngine();
        engine.register(FeatureFlag.builder("enterprise-sso")
                .addRule(TargetingRule.denyWhen("block-free-tier", List.of(
                        AttributeCondition.equalsTo("plan", "free")
                )))
                .addRule(TargetingRule.allowWhen("pro-apac-users", List.of(
                        AttributeCondition.in("plan", List.of("pro", "enterprise")),
                        AttributeCondition.startsWith("region", "ap-"),
                        AttributeCondition.greaterThan("seats", "10")
                )))
                .defaultValue(false)
                .build());

        EvaluationContext matching = EvaluationContext.builder()
                .userId("u-1")
                .attribute("plan", "enterprise")
                .attribute("region", "ap-northeast-2")
                .attribute("seats", "50")
                .build();
        EvaluationResult matchRes = engine.evaluate("enterprise-sso", matching);
        assertTrue(matchRes.enabled());
        assertEquals(EvaluationReason.TARGETING_RULE_MATCH, matchRes.reason());
        assertEquals("pro-apac-users", matchRes.matchedRule());

        EvaluationContext freeUser = EvaluationContext.builder()
                .userId("u-2")
                .attribute("plan", "free")
                .attribute("region", "ap-northeast-2")
                .attribute("seats", "100")
                .build();
        EvaluationResult denyRes = engine.evaluate("enterprise-sso", freeUser);
        assertFalse(denyRes.enabled());
        assertEquals("block-free-tier", denyRes.matchedRule());
    }

    @Test
    void deterministicPercentageRolloutIsConsistentAndStatisticallyBalanced() {
        FeatureFlagEngine engine = new FeatureFlagEngine();
        engine.register(FeatureFlag.builder("canary-search")
                .rolloutPercentage(25.0)
                .salt("release-2026-q4")
                .build());

        // Same user always gets the exact same result and bucket
        EvaluationResult first = engine.evaluate("canary-search", EvaluationContext.ofUser("user-42"));
        EvaluationResult second = engine.evaluate("canary-search", EvaluationContext.ofUser("user-42"));
        assertEquals(first, second);
        assertTrue(first.bucket() >= 0.0 && first.bucket() < 100.0);

        // Distribution over 2,000 users should be roughly ~25% (+/- 4%)
        int enabledCount = 0;
        int total = 2000;
        for (int i = 0; i < total; i++) {
            if (engine.isEnabled("canary-search", EvaluationContext.ofUser("user-" + i))) {
                enabledCount++;
            }
        }
        double ratio = (enabledCount * 100.0) / total;
        assertTrue(ratio >= 21.0 && ratio <= 29.0, "Expected ~25% rollout, got " + ratio + "%");
    }

    @Test
    void missingFlagAndBoundaryRolloutPercentages() {
        FeatureFlagEngine engine = new FeatureFlagEngine();
        EvaluationResult missing = engine.evaluate("unknown-flag", EvaluationContext.ofUser("u1"));
        assertFalse(missing.enabled());
        assertEquals(EvaluationReason.FLAG_NOT_FOUND, missing.reason());

        engine.register(FeatureFlag.builder("always-on").rolloutPercentage(100.0).build());
        assertTrue(engine.isEnabled("always-on", EvaluationContext.empty()));

        engine.register(FeatureFlag.builder("always-off").rolloutPercentage(0.0).defaultValue(false).build());
        assertFalse(engine.isEnabled("always-off", EvaluationContext.ofUser("u1")));
    }

    @Test
    void invalidInputsThrowIllegalArgumentException() {
        assertThrows(IllegalArgumentException.class, () -> FeatureFlag.builder(" ").build());
        assertThrows(IllegalArgumentException.class, () -> FeatureFlag.builder("f1").rolloutPercentage(-1.0));
        assertThrows(IllegalArgumentException.class, () -> FeatureFlag.builder("f1").rolloutPercentage(100.1));
        assertThrows(IllegalArgumentException.class, () -> new FeatureFlagEngine().evaluate("", EvaluationContext.empty()));
    }
}

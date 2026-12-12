package com.msp.val.decisiontable;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static com.msp.val.decisiontable.ColumnPredicate.*;
import static org.junit.jupiter.api.Assertions.*;

class DecisionTableEngineTest {

    @Test
    void firstHitPolicyReturnsFirstMatchingRule() {
        DecisionTableEngine table = DecisionTableEngine.builder(HitPolicy.FIRST)
                .rule("vip-high", Map.of("tier", eq("VIP"), "amount", gt(1000)), Map.of("discount", 20))
                .rule("vip-any", Map.of("tier", eq("VIP"), "amount", any()), Map.of("discount", 10))
                .rule("default", Map.of("tier", any()), Map.of("discount", 0))
                .build();

        DecisionResult res = table.evaluate(Map.of("tier", "VIP", "amount", 1500));
        assertTrue(res.matched());
        assertEquals(List.of("vip-high"), res.matchedRuleIds());
        assertEquals(20, res.output().get("discount"));
    }

    @Test
    void uniqueHitPolicySucceedsOnSingleMatchAndThrowsOnOverlap() {
        DecisionTableEngine table = DecisionTableEngine.builder(HitPolicy.UNIQUE)
                .rule("r-low", Map.of("score", lt(500)), Map.of("risk", "HIGH"))
                .rule("r-mid", Map.of("score", between(450, 700)), Map.of("risk", "MEDIUM"))
                .rule("r-high", Map.of("score", gt(700)), Map.of("risk", "LOW"))
                .build();

        DecisionResult ok = table.evaluate(Map.of("score", 750));
        assertTrue(ok.matched());
        assertEquals("LOW", ok.output().get("risk"));

        UniqueHitPolicyViolationException ex = assertThrows(
                UniqueHitPolicyViolationException.class,
                () -> table.evaluate(Map.of("score", 480)));
        assertEquals(List.of("r-low", "r-mid"), ex.matchedRuleIds());
    }

    @Test
    void priorityHitPolicySelectsHighestPriorityMatch() {
        DecisionTableEngine table = DecisionTableEngine.builder(HitPolicy.PRIORITY)
                .rule("r-base", 10, Map.of("country", in("US", "KR")), Map.of("route", "STANDARD"))
                .rule("r-express", 100, Map.of("country", eq("KR"), "weight", lte(5)), Map.of("route", "EXPRESS"))
                .rule("r-eco", 50, Map.of("country", eq("KR")), Map.of("route", "ECO"))
                .build();

        DecisionResult res = table.evaluate(Map.of("country", "KR", "weight", 3.5));
        assertTrue(res.matched());
        assertEquals(List.of("r-express"), res.matchedRuleIds());
        assertEquals("EXPRESS", res.output().get("route"));
    }

    @Test
    void collectHitPolicyAggregatesAllMatchingOutputs() {
        DecisionTableEngine table = DecisionTableEngine.builder(HitPolicy.COLLECT)
                .rule("promo-new", Map.of("isNewUser", eq(true)), Map.of("coupon", "WELCOME10"))
                .rule("promo-kr", Map.of("region", in("KR", "JP")), Map.of("coupon", "APAC5"))
                .rule("promo-big", Map.of("cartTotal", between(100, 500)), Map.of("coupon", "FREESHIP"))
                .build();

        DecisionResult res = table.evaluate(Map.of(
                "isNewUser", true,
                "region", "KR",
                "cartTotal", new BigDecimal("250.00")));
        assertTrue(res.matched());
        assertEquals(List.of("promo-new", "promo-kr", "promo-big"), res.matchedRuleIds());
        assertEquals(3, res.collectedOutputs().size());
    }

    @Test
    void numericPredicatesSupportCrossTypeComparisonAndMissingValues() {
        DecisionTableEngine table = DecisionTableEngine.builder(HitPolicy.FIRST)
                .rule("exact-num", Map.of("count", eq(10), "rate", gte(0.5)), Map.of("ok", true))
                .build();

        assertTrue(table.evaluate(Map.of("count", 10L, "rate", new BigDecimal("0.50"))).matched());
        assertFalse(table.evaluate(Map.of("count", 10)).matched());
        assertFalse(table.evaluate(Map.of("count", "10", "rate", 0.9)).matched());
    }

    @Test
    void unmatchedReturnsEmptyAndInvalidInputsRejected() {
        DecisionTableEngine table = DecisionTableEngine.builder(HitPolicy.FIRST)
                .rule("only-admin", Map.of("role", eq("ADMIN")), Map.of("allow", true))
                .build();

        DecisionResult unmatched = table.evaluate(Map.of("role", "GUEST"));
        assertFalse(unmatched.matched());
        assertTrue(unmatched.output().isEmpty());
        assertTrue(unmatched.matchedRuleIds().isEmpty());

        assertThrows(IllegalArgumentException.class, () -> ColumnPredicate.between(10, 5));
        assertThrows(IllegalArgumentException.class, () -> DecisionTableEngine.builder(HitPolicy.FIRST)
                .rule("dup", Map.of(), Map.of())
                .rule("dup", Map.of(), Map.of())
                .build());
    }
}

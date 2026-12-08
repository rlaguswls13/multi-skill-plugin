package com.msp.dsl.jsonlogic;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class JsonLogicEvaluatorTest {

    private final JsonLogicEvaluator evaluator = new JsonLogicEvaluator();

    @Test
    void resolvesNestedVarPathsAndDefaults() {
        Map<String, Object> data = Map.of(
                "user", Map.of("name", "Bob", "tier", "PRO"),
                "scores", List.of(10, 20, 30)
        );
        assertEquals("Bob", evaluator.apply(Map.of("var", "user.name"), data));
        assertEquals(20, evaluator.apply(Map.of("var", "scores.1"), data));
        assertEquals("FREE", evaluator.apply(Map.of("var", List.of("user.missing", "FREE")), data));
        assertEquals(data, evaluator.apply(Map.of("var", ""), data));
    }

    @Test
    void evaluatesMultiBranchIfStatements() {
        Map<String, Object> rule = Map.of(
                "if", List.of(
                        Map.of(">=", List.of(Map.of("var", "score"), 90)), "A",
                        Map.of(">=", List.of(Map.of("var", "score"), 80)), "B",
                        "C"
                )
        );
        assertEquals("A", evaluator.apply(rule, Map.of("score", 95)));
        assertEquals("B", evaluator.apply(rule, Map.of("score", 82)));
        assertEquals("C", evaluator.apply(rule, Map.of("score", 60)));
    }

    @Test
    void evaluatesComparisonsIncludingChainedRangeChecks() {
        Map<String, Object> between = Map.of("<", List.of(0, Map.of("var", "temp"), 100));
        assertTrue(evaluator.applyAsBoolean(between, Map.of("temp", 50)));
        assertFalse(evaluator.applyAsBoolean(between, Map.of("temp", 100)));
        assertFalse(evaluator.applyAsBoolean(between, Map.of("temp", -5)));

        assertTrue(evaluator.applyAsBoolean(Map.of("==", List.of(10, 10.0)), Map.of()));
        assertTrue(evaluator.applyAsBoolean(Map.of("!=", List.of("a", "b")), Map.of()));
        assertTrue(evaluator.applyAsBoolean(Map.of("<=", List.of(5, 5, 10)), Map.of()));
        assertTrue(evaluator.applyAsBoolean(Map.of(">", List.of(10, 5)), Map.of()));
    }

    @Test
    void evaluatesLogicalAndOrNotWithShortCircuit() {
        Map<String, Object> andRule = Map.of("and", List.of(true, "hello", 42));
        assertEquals(42, evaluator.apply(andRule, Map.of()));

        Map<String, Object> orRule = Map.of("or", List.of(false, 0, "fallback", "ignored"));
        assertEquals("fallback", evaluator.apply(orRule, Map.of()));

        assertTrue(evaluator.applyAsBoolean(Map.of("!", List.of(false)), Map.of()));
        assertFalse(evaluator.applyAsBoolean(Map.of("!", List.of("non-empty")), Map.of()));
    }

    @Test
    void evaluatesArithmeticOperators() {
        assertEquals(15.0, (Double) evaluator.apply(Map.of("+", List.of(4, 5, 6)), Map.of()), 1e-9);
        assertEquals(7.0, (Double) evaluator.apply(Map.of("-", List.of(10, 3)), Map.of()), 1e-9);
        assertEquals(-5.0, (Double) evaluator.apply(Map.of("-", List.of(5)), Map.of()), 1e-9);
        assertEquals(24.0, (Double) evaluator.apply(Map.of("*", List.of(2, 3, 4)), Map.of()), 1e-9);
        assertEquals(2.5, (Double) evaluator.apply(Map.of("/", List.of(5, 2)), Map.of()), 1e-9);
    }

    @Test
    void evaluatesInAndMissingOperators() {
        assertTrue(evaluator.applyAsBoolean(Map.of("in", List.of("Spring", "Spring Boot")), Map.of()));
        assertTrue(evaluator.applyAsBoolean(Map.of("in", List.of("KR", List.of("US", "KR", "JP"))), Map.of()));
        assertFalse(evaluator.applyAsBoolean(Map.of("in", List.of("FR", List.of("US", "KR"))), Map.of()));

        Map<String, Object> data = Map.of("email", "a@b.com", "phone", "");
        Object missing = evaluator.apply(Map.of("missing", List.of("email", "phone", "address")), data);
        assertEquals(List.of("phone", "address"), missing);
    }

    @Test
    void evaluatesComplexDiscountEligibilityRule() {
        Map<String, Object> rule = Map.of(
                "and", List.of(
                        Map.of(">=", List.of(Map.of("var", "order.total"), 50000)),
                        Map.of("or", List.of(
                                Map.of("==", List.of(Map.of("var", "user.tier"), "VIP")),
                                Map.of("in", List.of("WELCOME10", Map.of("var", "coupons")))
                        ))
                )
        );

        Map<String, Object> eligibleData = Map.of(
                "order", Map.of("total", 65000),
                "user", Map.of("tier", "STANDARD"),
                "coupons", List.of("WELCOME10")
        );
        Map<String, Object> ineligibleData = Map.of(
                "order", Map.of("total", 30000),
                "user", Map.of("tier", "VIP"),
                "coupons", List.of()
        );

        assertTrue(evaluator.applyAsBoolean(rule, eligibleData));
        assertFalse(evaluator.applyAsBoolean(rule, ineligibleData));
    }

    @Test
    void rejectsUnknownOperatorAndDivisionByZero() {
        assertThrows(JsonLogicException.class, () -> evaluator.apply(Map.of("unknownOp", List.of(1)), Map.of()));
        assertThrows(JsonLogicException.class, () -> evaluator.apply(Map.of("/", List.of(10, 0)), Map.of()));
    }
}

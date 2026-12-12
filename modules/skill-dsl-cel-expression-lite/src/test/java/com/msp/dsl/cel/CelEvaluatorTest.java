package com.msp.dsl.cel;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class CelEvaluatorTest {

    record User(String id, String role, List<String> scopes) {}

    @Test
    void evaluatesNestedDotAccessAndBooleanPolicy() {
        Map<String, Object> ctx = Map.of(
                "request", Map.of(
                        "method", "DELETE",
                        "user", new User("u-1", "admin", List.of("read", "write", "delete"))
                )
        );

        assertTrue(CelEvaluator.evalBoolean(
                "request.user.role == \"admin\" && \"delete\" in request.user.scopes", ctx));
        assertFalse(CelEvaluator.evalBoolean(
                "request.user.role == \"guest\" || request.method == \"GET\"", ctx));
    }

    @Test
    void evaluatesStringMethodsAndSize() {
        Map<String, Object> ctx = Map.of(
                "email", "alice@corp.example.com",
                "tags", List.of("prod", "tier-1", "kr")
        );

        assertTrue(CelEvaluator.evalBoolean(
                "email.startsWith('alice') && email.endsWith('.example.com') && email.contains('@corp')", ctx));
        assertEquals(3L, CelEvaluator.eval("size(tags)", ctx));
        assertEquals(22L, CelEvaluator.eval("email.size()", ctx));
        assertTrue(CelEvaluator.evalBoolean("tags.contains('tier-1')", ctx));
    }

    @Test
    void evaluatesTernaryAndShortCircuitLogic() {
        Map<String, Object> ctx = Map.of("score", 85, "divisor", 0);

        assertEquals("PASS", CelEvaluator.eval("score >= 80 ? 'PASS' : 'FAIL'", ctx));
        assertEquals("FAIL", CelEvaluator.eval("score >= 90 ? 'PASS' : 'FAIL'", ctx));
        // Short-circuit prevents division by zero
        assertFalse(CelEvaluator.evalBoolean("divisor != 0 && (100 / divisor) > 5", ctx));
        assertTrue(CelEvaluator.evalBoolean("divisor == 0 || (100 / divisor) > 5", ctx));
    }

    @Test
    void evaluatesInMembershipWithListAndMapLiterals() {
        Map<String, Object> ctx = Map.of("region", "ap-northeast-2", "tier", "gold");

        assertTrue(CelEvaluator.evalBoolean("region in ['ap-northeast-2', 'us-east-1']", ctx));
        assertFalse(CelEvaluator.evalBoolean("region in ['eu-west-1', 'us-west-2']", ctx));
        assertTrue(CelEvaluator.evalBoolean("tier in {'gold': 10, 'silver': 5}", ctx));
        assertEquals(10L, CelEvaluator.eval("{'gold': 10, 'silver': 5}[tier]", ctx));
    }

    @Test
    void compilesOnceAndEvaluatesAcrossMultipleContexts() {
        CelExpression policy = CelEvaluator.compile("age >= 18 && !(country in ['BLOCKED'])");
        assertTrue(policy.evaluateAsBoolean(Map.of("age", 25, "country", "KR")));
        assertFalse(policy.evaluateAsBoolean(Map.of("age", 16, "country", "KR")));
        assertFalse(policy.evaluateAsBoolean(Map.of("age", 30, "country", "BLOCKED")));
    }

    @Test
    void rejectsInvalidSyntaxAndUnsafeReflectionAccess() {
        assertThrows(CelException.class, () -> CelEvaluator.compile(""));
        assertThrows(CelException.class, () -> CelEvaluator.compile("a == "));
        assertThrows(CelException.class, () -> CelEvaluator.eval("missingVar == 1", Map.of()));
        assertThrows(CelException.class, () -> CelEvaluator.eval("user.class", Map.of("user", new User("1", "a", List.of()))));
        assertThrows(CelException.class, () -> CelEvaluator.evalBoolean("1 + 2", Map.of()));
    }
}

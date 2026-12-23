package com.msp.dsl.astguard;

import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SafeEvalAstWhitelistGuardTest {

    @Test
    void approvesWhitelistedArithmeticExpression() {
        var r = SafeEvalAstWhitelistGuard.check("price * qty + tax", Set.of("price", "qty", "tax"));
        assertTrue(r.safe());
        assertTrue(r.violations().isEmpty());
    }

    @Test
    void blocksDangerousReflectionAndRuntimeTokens() {
        var r = SafeEvalAstWhitelistGuard.check("Runtime.getRuntime().exec('id')", Set.of("price"));
        assertFalse(r.safe());
        assertTrue(r.violations().stream().anyMatch(v -> v.contains("Runtime")));
    }

    @Test
    void blocksUnauthorizedIdentifiersAndSemicolon() {
        var r = SafeEvalAstWhitelistGuard.check("secret; x + 1", Set.of("x"));
        assertFalse(r.safe());
        assertTrue(r.violations().size() >= 2);
    }
}

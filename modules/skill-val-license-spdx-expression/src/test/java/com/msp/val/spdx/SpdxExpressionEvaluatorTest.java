package com.msp.val.spdx;

import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class SpdxExpressionEvaluatorTest {

    @Test
    void evaluatesAndOrParenthesesAndWithExceptions() {
        Set<String> permissive = Set.of("MIT", "Apache-2.0", "BSD-3-Clause");
        assertTrue(SpdxExpressionEvaluator.isSatisfiedBy("(MIT OR GPL-3.0-only) AND Apache-2.0", permissive));
        assertFalse(SpdxExpressionEvaluator.isSatisfiedBy("MIT AND GPL-3.0-only", permissive));
        assertTrue(SpdxExpressionEvaluator.isSatisfiedBy("Apache-2.0 WITH LLVM-exception", permissive));
    }

    @Test
    void respectsOperatorPrecedenceAndOverOr() {
        // GPL OR MIT AND Apache -> GPL OR (MIT AND Apache)
        assertTrue(SpdxExpressionEvaluator.isSatisfiedBy("GPL-3.0 OR MIT AND Apache-2.0", Set.of("MIT", "Apache-2.0")));
        assertFalse(SpdxExpressionEvaluator.isSatisfiedBy("GPL-3.0 OR MIT AND Apache-2.0", Set.of("MIT")));
    }

    @Test
    void rejectsMalformedExpressions() {
        assertThrows(IllegalArgumentException.class, () -> SpdxExpressionEvaluator.isSatisfiedBy("(MIT", Set.of("MIT")));
        assertThrows(IllegalArgumentException.class, () -> SpdxExpressionEvaluator.isSatisfiedBy("   ", Set.of("MIT")));
    }
}

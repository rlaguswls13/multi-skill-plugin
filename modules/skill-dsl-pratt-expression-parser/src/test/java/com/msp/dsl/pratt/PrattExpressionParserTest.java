package com.msp.dsl.pratt;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class PrattExpressionParserTest {

    private final PrattExpressionParser parser = new PrattExpressionParser();

    @Test
    void arithmeticPrecedenceAndRightAssociativePower() {
        assertEquals(14.0, parser.evaluateDouble("2 + 3 * 4", Map.of()), 1e-9);
        assertEquals(20.0, parser.evaluateDouble("(2 + 3) * 4", Map.of()), 1e-9);
        // Right-associative: 2 ^ (3 ^ 2) = 2 ^ 9 = 512
        assertEquals(512.0, parser.evaluateDouble("2 ^ 3 ^ 2", Map.of()), 1e-9);
        assertEquals(-9.0, parser.evaluateDouble("-3 ^ 2", Map.of()), 1e-9);
        assertEquals(9.0, parser.evaluateDouble("(-3) ^ 2", Map.of()), 1e-9);
    }

    @Test
    void unaryOperatorsAndComparisons() {
        assertTrue(parser.evaluateBoolean("10 > 5 && 5 >= 5", Map.of()));
        assertTrue(parser.evaluateBoolean("3 < 4 && 4 <= 4 && 2 != 3 && 2 == 2.0", Map.of()));
        assertTrue(parser.evaluateBoolean("!(5 < 2)", Map.of()));
        assertEquals(7.5, parser.evaluateDouble("--7.5", Map.of()), 1e-9);
    }

    @Test
    void shortCircuitBooleanLogicPreventsDivisionByZero() {
        assertFalse(parser.evaluateBoolean("false && (10 / 0 > 1)", Map.of()));
        assertTrue(parser.evaluateBoolean("true || (10 / 0 > 1)", Map.of()));
    }

    @Test
    void variablesAndBuiltInFunctions() {
        Map<String, Object> vars = Map.of(
                "price", 120.0,
                "discount", 15.0,
                "delta", -42.5,
                "vip", true
        );
        assertEquals(105.0, parser.evaluateDouble("price - discount", vars), 1e-9);
        assertEquals(42.5, parser.evaluateDouble("abs(delta)", vars), 1e-9);
        assertEquals(120.0, parser.evaluateDouble("max(price, discount, 50)", vars), 1e-9);
        assertEquals(15.0, parser.evaluateDouble("min(price, discount, 50)", vars), 1e-9);
        assertTrue(parser.evaluateBoolean("vip && (price - discount) >= 100", vars));
    }

    @Test
    void customRegisteredFunctions() {
        PrattExpressionParser custom = new PrattExpressionParser();
        custom.registerFunction("clamp", args -> {
            double val = ((Number) args.get(0)).doubleValue();
            double lo = ((Number) args.get(1)).doubleValue();
            double hi = ((Number) args.get(2)).doubleValue();
            return Math.max(lo, Math.min(hi, val));
        });

        assertEquals(100.0, custom.evaluateDouble("clamp(150, 0, 100)", Map.of()), 1e-9);
        assertEquals(0.0, custom.evaluateDouble("clamp(-10, 0, 100)", Map.of()), 1e-9);
    }

    @Test
    void stringComparisonsAndAstReuse() {
        Expr ast = parser.parse("tier == 'GOLD' && score >= 80");
        assertTrue((Boolean) parser.evaluate(ast, Map.of("tier", "GOLD", "score", 95)));
        assertFalse((Boolean) parser.evaluate(ast, Map.of("tier", "SILVER", "score", 95)));
    }

    @Test
    void invalidSyntaxDivisionByZeroAndUndefinedVariableThrowException() {
        assertThrows(ExpressionException.class, () -> parser.parse(""));
        assertThrows(ExpressionException.class, () -> parser.parse("2 + * 3"));
        assertThrows(ExpressionException.class, () -> parser.parse("(1 + 2"));
        assertThrows(ExpressionException.class, () -> parser.evaluate("10 / 0", Map.of()));
        assertThrows(ExpressionException.class, () -> parser.evaluate("unknownVar + 1", Map.of()));
        assertThrows(ExpressionException.class, () -> parser.evaluate("noSuchFn(1)", Map.of()));
    }
}

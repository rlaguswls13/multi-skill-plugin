package com.msp.dsl.rpn;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class ShuntingYardEvaluatorTest {

    @Test
    void convertsClassicInfixToRpnWithRightAssociativeExponentiation() {
        List<String> rpn = ShuntingYardEvaluator.toRpnDefault("3 + 4 * 2 / (1 - 5) ^ 2 ^ 3");
        assertEquals(List.of("3", "4", "2", "*", "1", "5", "-", "2", "3", "^", "^", "/", "+"), rpn);
        assertEquals(3.0001220703125, ShuntingYardEvaluator.evalDefault("3 + 4 * 2 / (1 - 5) ^ 2 ^ 3"), 1e-12);
        assertEquals(512.0, ShuntingYardEvaluator.evalDefault("2 ^ 3 ^ 2"), 1e-9);
    }

    @Test
    void evaluatesUnaryMinusModuloAndParentheses() {
        assertEquals(2.0, ShuntingYardEvaluator.evalDefault("-3 + 5"), 1e-9);
        assertEquals(-6.0, ShuntingYardEvaluator.evalDefault("2 * -3"), 1e-9);
        assertEquals(-7.0, ShuntingYardEvaluator.evalDefault("-(3 + 4)"), 1e-9);
        assertEquals(0.125, ShuntingYardEvaluator.evalDefault("2 ^ -3"), 1e-9);
        assertEquals(-4.0, ShuntingYardEvaluator.evalDefault("-2 ^ 2"), 1e-9);
        assertEquals(2.0, ShuntingYardEvaluator.evalDefault("17 % 5"), 1e-9);
    }

    @Test
    void evaluatesBuiltInFunctionsAndVariables() {
        double result = ShuntingYardEvaluator.evalDefault(
                "sqrt(abs(x)) + sin(0) + cos(0) * factor",
                Map.of("x", -16, "factor", 2.5)
        );
        assertEquals(6.5, result, 1e-9);
    }

    @Test
    void supportsCustomRegisteredUnaryFunction() {
        ShuntingYardEvaluator evaluator = new ShuntingYardEvaluator()
                .registerFunction("doubleIt", v -> v * 2.0);
        assertEquals(22.0, evaluator.evaluate("doubleIt(x + 1)", Map.of("x", 10)), 1e-9);
    }

    @Test
    void rejectsDivisionByZeroAndNegativeSqrt() {
        assertThrows(RpnException.class, () -> ShuntingYardEvaluator.evalDefault("10 / 0"));
        assertThrows(RpnException.class, () -> ShuntingYardEvaluator.evalDefault("10 % 0"));
        assertThrows(RpnException.class, () -> ShuntingYardEvaluator.evalDefault("sqrt(-9)"));
    }

    @Test
    void rejectsMalformedExpressionsAndUndefinedVariables() {
        assertThrows(RpnException.class, () -> ShuntingYardEvaluator.evalDefault(""));
        assertThrows(RpnException.class, () -> ShuntingYardEvaluator.evalDefault("(1 + 2"));
        assertThrows(RpnException.class, () -> ShuntingYardEvaluator.evalDefault("1 + 2)"));
        assertThrows(RpnException.class, () -> ShuntingYardEvaluator.evalDefault("unknownVar + 1", Map.of()));
        assertThrows(RpnException.class, () -> ShuntingYardEvaluator.evalDefault("unknownFn(4)"));
    }
}

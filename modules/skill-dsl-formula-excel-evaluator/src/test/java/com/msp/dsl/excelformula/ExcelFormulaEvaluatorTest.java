package com.msp.dsl.excelformula;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class ExcelFormulaEvaluatorTest {

    @Test
    void evaluatesArithmeticCellRefsAndAggregateFunctions() {
        Map<String, Double> cells = Map.of("A1", 10.0, "A2", 20.0, "B1", 30.0);
        assertEquals(60.0, ExcelFormulaEvaluator.evaluate("=SUM(A1, A2, B1)", cells), 1e-9);
        assertEquals(20.0, ExcelFormulaEvaluator.evaluate("=AVERAGE(A1, A2, B1)", cells), 1e-9);
        assertEquals(25.0, ExcelFormulaEvaluator.evaluate("=(A1 + B1) / 2 + 5", cells), 1e-9);
    }

    @Test
    void evaluatesConditionalIfFunction() {
        Map<String, Double> cells = Map.of("A1", 120.0);
        assertEquals(10.0, ExcelFormulaEvaluator.evaluate("=IF(A1 >= 100, 10, 0)", cells), 1e-9);
        assertEquals(0.0, ExcelFormulaEvaluator.evaluate("=IF(A1 < 100, 10, 0)", cells), 1e-9);
    }

    @Test
    void rejectsUnknownCellAndDivisionByZero() {
        assertThrows(IllegalArgumentException.class, () -> ExcelFormulaEvaluator.evaluate("=Z9 + 1", Map.of()));
        assertThrows(ArithmeticException.class, () -> ExcelFormulaEvaluator.evaluate("=10 / 0", Map.of()));
    }
}

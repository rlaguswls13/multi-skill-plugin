package com.msp.dsl.pricesandbox;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class UnitPriceFormulaSandboxTest {

    @Test
    void evaluatesAllowlistedPricingFormulaWithBigDecimalPrecision() {
        var sb = new UnitPriceFormulaSandbox(Set.of("base", "qty", "discount"), 20, 2);
        BigDecimal total = sb.evaluate("base * qty * (1 - discount)",
                Map.of("base", new BigDecimal("19.99"), "qty", new BigDecimal("3"), "discount", new BigDecimal("0.10")));
        assertEquals(new BigDecimal("53.97"), total);
    }

    @Test
    void blocksDisallowedVariables() {
        var sb = new UnitPriceFormulaSandbox(Set.of("base"), 10, 2);
        assertThrows(SecurityException.class, () -> sb.evaluate("base + secret", Map.of("base", BigDecimal.TEN, "secret", BigDecimal.ONE)));
    }

    @Test
    void enforcesOperationBudget() {
        var sb = new UnitPriceFormulaSandbox(Set.of("x"), 2, 2);
        assertThrows(SecurityException.class, () -> sb.evaluate("x + x + x + x", Map.of("x", BigDecimal.ONE)));
    }
}

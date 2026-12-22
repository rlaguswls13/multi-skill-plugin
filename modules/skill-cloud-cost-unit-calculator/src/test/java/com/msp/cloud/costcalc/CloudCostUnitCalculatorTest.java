package com.msp.cloud.costcalc;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

class CloudCostUnitCalculatorTest {

    private final CloudCostUnitCalculator.RateCard rates = new CloudCostUnitCalculator.RateCard(
            new BigDecimal("0.04"),
            new BigDecimal("0.005"),
            new BigDecimal("0.10"),
            new BigDecimal("0.09"));

    @Test
    void calculatesExactComponentAndTotalCosts() {
        var usage = new CloudCostUnitCalculator.UsageSpec(4, 16, 100, 50, 10);
        var cost = CloudCostUnitCalculator.estimate(usage, rates);
        assertEquals(new BigDecimal("16.0000"), cost.computeCost());
        assertEquals(new BigDecimal("8.0000"), cost.memoryCost());
        assertEquals(new BigDecimal("5.0000"), cost.storageCost());
        assertEquals(new BigDecimal("0.9000"), cost.egressCost());
        assertEquals(new BigDecimal("29.9000"), cost.totalCost());
    }

    @Test
    void zeroUsageProducesZeroCost() {
        var cost = CloudCostUnitCalculator.estimate(new CloudCostUnitCalculator.UsageSpec(0, 0, 0, 0, 0), rates);
        assertEquals(new BigDecimal("0.0000"), cost.totalCost());
    }

    @Test
    void rejectsNegativeUsage() {
        assertThrows(IllegalArgumentException.class,
                () -> new CloudCostUnitCalculator.UsageSpec(-1, 4, 10, 0, 0));
    }
}

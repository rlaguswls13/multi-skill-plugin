package com.msp.fin.bondyield;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BondYieldPriceCalculatorTest {

    @Test
    void parBondPricesAtFaceValue() {
        double p = BondYieldPriceCalculator.price(1000.0, 0.05, 0.05, 5, 2);
        assertEquals(1000.0, p, 1e-6);
    }

    @Test
    void solvesYtmRoundTrip() {
        double p = BondYieldPriceCalculator.price(1000.0, 0.04, 0.06, 10, 2);
        assertTrue(p < 1000.0);
        double ytm = BondYieldPriceCalculator.yieldToMaturity(1000.0, 0.04, p, 10, 2);
        assertEquals(0.06, ytm, 1e-6);
    }

    @Test
    void computesZeroCouponDurationEqualToMaturity() {
        double d = BondYieldPriceCalculator.macaulayDuration(1000.0, 0.0, 0.05, 7, 1);
        assertEquals(7.0, d, 1e-6);
        assertThrows(IllegalArgumentException.class, () -> BondYieldPriceCalculator.price(-1, 0.05, 0.05, 1, 1));
    }
}

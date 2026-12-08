package com.msp.fin.krvat;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class KoreanVatCalculatorTest {

    @Test
    void reverseCalculatesTaxInclusiveExactMultipleOfEleven() {
        VatBreakdown res = KoreanVatCalculator.fromTaxInclusive(11_000L);
        assertEquals(10_000L, res.supplyPrice());
        assertEquals(1_000L, res.vatAmount());
        assertEquals(11_000L, res.totalAmount());
    }

    @Test
    void reverseCalculatesTaxInclusiveTenThousandWithDifferentRoundingModes() {
        // 10000 / 1.1 = 9090.9090...
        VatBreakdown halfUp = KoreanVatCalculator.fromTaxInclusive(10_000L, KrVatRoundingMode.HALF_UP);
        assertEquals(9_091L, halfUp.supplyPrice());
        assertEquals(909L, halfUp.vatAmount());
        assertEquals(10_000L, halfUp.totalAmount());

        VatBreakdown floor = KoreanVatCalculator.fromTaxInclusive(10_000L, KrVatRoundingMode.FLOOR);
        assertEquals(9_090L, floor.supplyPrice());
        assertEquals(910L, floor.vatAmount());
        assertEquals(10_000L, floor.totalAmount());
    }

    @Test
    void forwardCalculatesTaxExclusiveWithHalfUpFloorAndBankersRounding() {
        // 15 * 0.10 = 1.5 -> FLOOR=1, HALF_UP=2, BANKERS(HALF_EVEN)=2
        // 25 * 0.10 = 2.5 -> FLOOR=2, HALF_UP=3, BANKERS(HALF_EVEN)=2
        VatBreakdown floor25 = KoreanVatCalculator.fromTaxExclusive(25L, KrVatRoundingMode.FLOOR);
        assertEquals(2L, floor25.vatAmount());
        assertEquals(27L, floor25.totalAmount());

        VatBreakdown halfUp25 = KoreanVatCalculator.fromTaxExclusive(25L, KrVatRoundingMode.HALF_UP);
        assertEquals(3L, halfUp25.vatAmount());
        assertEquals(28L, halfUp25.totalAmount());

        VatBreakdown bankers25 = KoreanVatCalculator.fromTaxExclusive(25L, KrVatRoundingMode.BANKERS);
        assertEquals(2L, bankers25.vatAmount());
        assertEquals(27L, bankers25.totalAmount());

        VatBreakdown bankers15 = KoreanVatCalculator.fromTaxExclusive(15L, KrVatRoundingMode.BANKERS);
        assertEquals(2L, bankers15.vatAmount());
        assertEquals(17L, bankers15.totalAmount());
    }

    @Test
    void handlesZeroAmountAndTaxExemptItems() {
        VatBreakdown zero = KoreanVatCalculator.fromTaxInclusive(0L);
        assertEquals(0L, zero.supplyPrice());
        assertEquals(0L, zero.vatAmount());
        assertEquals(0L, zero.totalAmount());

        VatBreakdown exempt = KoreanVatCalculator.taxExempt(50_000L);
        assertEquals(50_000L, exempt.supplyPrice());
        assertEquals(0L, exempt.vatAmount());
        assertEquals(50_000L, exempt.totalAmount());
        assertEquals(BigDecimal.ZERO, exempt.vatRate());
    }

    @Test
    void rejectsNegativeAmountsAndNegativeRates() {
        assertThrows(IllegalArgumentException.class, () -> KoreanVatCalculator.fromTaxInclusive(-100L));
        assertThrows(IllegalArgumentException.class, () -> KoreanVatCalculator.fromTaxExclusive(-1L));
        assertThrows(IllegalArgumentException.class, () -> KoreanVatCalculator.taxExempt(-1L));
        assertThrows(IllegalArgumentException.class, () -> KoreanVatCalculator.fromTaxInclusive(
                1000L, new BigDecimal("-0.10"), KrVatRoundingMode.HALF_UP));
    }
}

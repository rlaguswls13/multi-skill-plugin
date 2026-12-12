package com.msp.fin.krwht;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class KoreanWithholdingTaxCalculatorTest {

    @Test
    void calculatesBusinessIncome3Point3PercentWith10WonTruncation() {
        WithholdingTaxResult round = KoreanWithholdingTaxCalculator.calculateBusinessIncome(1_000_000L);
        assertEquals(0L, round.necessaryExpense());
        assertEquals(1_000_000L, round.taxableBase());
        assertEquals(30_000L, round.nationalIncomeTax());
        assertEquals(3_000L, round.localIncomeTax());
        assertEquals(33_000L, round.totalWithholdingTax());
        assertEquals(967_000L, round.netPayAmount());
        assertFalse(round.smallAmountExempt());

        // 123,456 * 0.03 = 3,703.68 -> 10-won truncated to 3,700
        // local: 3,700 * 0.10 = 370 -> 370; total = 4,070; net = 119,386
        WithholdingTaxResult odd = KoreanWithholdingTaxCalculator.calculateBusinessIncome(123_456L);
        assertEquals(3_700L, odd.nationalIncomeTax());
        assertEquals(370L, odd.localIncomeTax());
        assertEquals(4_070L, odd.totalWithholdingTax());
        assertEquals(119_386L, odd.netPayAmount());
    }

    @Test
    void calculatesOtherIncome8Point8PercentWith60PercentExpenseDeduction() {
        WithholdingTaxResult res = KoreanWithholdingTaxCalculator.calculateOtherIncome(1_000_000L);
        assertEquals(600_000L, res.necessaryExpense());
        assertEquals(400_000L, res.taxableBase());
        assertEquals(80_000L, res.nationalIncomeTax());
        assertEquals(8_000L, res.localIncomeTax());
        assertEquals(88_000L, res.totalWithholdingTax());
        assertEquals(912_000L, res.netPayAmount());
    }

    @Test
    void appliesOtherIncomeSmallAmountExemptionWhenEnabled() {
        // Gross 125,000 -> 60% expense (75,000) -> taxable 50,000 <= 50,000 -> exempt!
        WithholdingTaxResult exempt = KoreanWithholdingTaxCalculator.calculateOtherIncome(125_000L, true);
        assertTrue(exempt.smallAmountExempt());
        assertEquals(0L, exempt.totalWithholdingTax());
        assertEquals(125_000L, exempt.netPayAmount());

        // Gross 125,010 -> taxable 50,004 > 50,000 -> taxed
        WithholdingTaxResult taxed = KoreanWithholdingTaxCalculator.calculateOtherIncome(125_010L, true);
        assertFalse(taxed.smallAmountExempt());
        assertEquals(10_000L, taxed.nationalIncomeTax());
        assertEquals(1_000L, taxed.localIncomeTax());
        assertEquals(11_000L, taxed.totalWithholdingTax());
    }

    @Test
    void calculatesInterestAndDividend15Point4Percent() {
        WithholdingTaxResult res = KoreanWithholdingTaxCalculator.calculateInterestOrDividend(1_000_000L);
        assertEquals(140_000L, res.nationalIncomeTax());
        assertEquals(14_000L, res.localIncomeTax());
        assertEquals(154_000L, res.totalWithholdingTax());
        assertEquals(846_000L, res.netPayAmount());

        // 5,555 * 0.14 = 777.7 -> 770; local: 770 * 0.10 = 77 -> 70; total = 840
        WithholdingTaxResult small = KoreanWithholdingTaxCalculator.calculateInterestOrDividend(5_555L);
        assertEquals(770L, small.nationalIncomeTax());
        assertEquals(70L, small.localIncomeTax());
        assertEquals(840L, small.totalWithholdingTax());
        assertEquals(4_715L, small.netPayAmount());
    }

    @Test
    void supportsZeroAmountAndCustomWithholdingRates() {
        WithholdingTaxResult zero = KoreanWithholdingTaxCalculator.calculateBusinessIncome(0L);
        assertEquals(0L, zero.totalWithholdingTax());
        assertEquals(0L, zero.netPayAmount());

        // E.g. 22% prize/lottery withholding (20% national + 2% local, 0% expense)
        WithholdingTaxResult custom = KoreanWithholdingTaxCalculator.calculateCustom(
                1_000_000L, BigDecimal.ZERO, new BigDecimal("0.20"), new BigDecimal("0.10"));
        assertEquals(WithholdingTaxType.CUSTOM, custom.taxType());
        assertEquals(200_000L, custom.nationalIncomeTax());
        assertEquals(20_000L, custom.localIncomeTax());
        assertEquals(220_000L, custom.totalWithholdingTax());
        assertEquals(780_000L, custom.netPayAmount());
    }

    @Test
    void rejectsNegativeAmountAndInvalidParameters() {
        assertThrows(IllegalArgumentException.class,
                () -> KoreanWithholdingTaxCalculator.calculateBusinessIncome(-1L));
        assertThrows(IllegalArgumentException.class,
                () -> KoreanWithholdingTaxCalculator.calculate(100_000L, WithholdingTaxType.CUSTOM));
        assertThrows(IllegalArgumentException.class,
                () -> KoreanWithholdingTaxCalculator.truncateTo10Won(-10L));
        assertThrows(IllegalArgumentException.class,
                () -> KoreanWithholdingTaxCalculator.calculateCustom(
                        100_000L, new BigDecimal("1.5"), new BigDecimal("0.10"), new BigDecimal("0.10")));
    }
}

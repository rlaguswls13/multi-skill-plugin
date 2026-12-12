package com.msp.fin.krincometax;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class KoreanIncomeTaxCalculatorTest {

    @Test
    void calculatesFirstAndSecondBracketsWithExactProgressiveDeduction() {
        KoreanIncomeTaxCalculator calc = KoreanIncomeTaxCalculator.standard();

        // Bracket 1: 10,000,000 * 6% = 600,000; local = 60,000; total = 660,000
        IncomeTaxReport b1 = calc.calculate(10_000_000L);
        assertEquals(1, b1.appliedBracketIndex());
        assertEquals(600_000L, b1.nationalIncomeTax());
        assertEquals(60_000L, b1.localIncomeTax());
        assertEquals(660_000L, b1.totalTax());
        assertEquals(new BigDecimal("0.06"), b1.marginalRate());
        assertEquals(new BigDecimal("0.066000"), b1.effectiveRate());

        // Bracket 2 boundary: 50,000,000 * 15% - 1,260,000 = 6,240,000; local = 624,000
        IncomeTaxReport b2 = calc.calculate(50_000_000L);
        assertEquals(2, b2.appliedBracketIndex());
        assertEquals(6_240_000L, b2.nationalIncomeTax());
        assertEquals(624_000L, b2.localIncomeTax());
        assertEquals(6_864_000L, b2.totalTax());
        assertEquals(new BigDecimal("0.15"), b2.marginalRate());
        assertEquals(2, b2.breakdown().size());
    }

    @Test
    void calculatesMiddleAndTop45PercentBracketsAccurately() {
        KoreanIncomeTaxCalculator calc = KoreanIncomeTaxCalculator.standard();

        // Bracket 3: 80,000,000 * 24% - 5,760,000 = 13,440,000; local = 1,344,000
        IncomeTaxReport b3 = calc.calculate(80_000_000L);
        assertEquals(3, b3.appliedBracketIndex());
        assertEquals(13_440_000L, b3.nationalIncomeTax());
        assertEquals(1_344_000L, b3.localIncomeTax());
        assertEquals(14_784_000L, b3.totalTax());
        assertEquals(new BigDecimal("0.24"), b3.marginalRate());

        // Bracket 8 (top 45%): 1,200,000,000 * 45% - 65,940,000 = 474,060,000
        IncomeTaxReport top = calc.calculate(1_200_000_000L);
        assertEquals(8, top.appliedBracketIndex());
        assertEquals(474_060_000L, top.nationalIncomeTax());
        assertEquals(47_406_000L, top.localIncomeTax());
        assertEquals(521_466_000L, top.totalTax());
        assertEquals(new BigDecimal("0.45"), top.marginalRate());
        assertEquals(8, top.breakdown().size());

        // Sum of per-bracket slice taxes equals national income tax on clean boundaries
        long sliceSum = top.breakdown().stream().mapToLong(BracketAllocation::taxAmount).sum();
        assertEquals(top.nationalIncomeTax(), sliceSum);
    }

    @Test
    void verifiesContinuityAcrossAllEightBracketBoundaries() {
        KoreanIncomeTaxCalculator calc = KoreanIncomeTaxCalculator.standard();
        long[] boundaries = {
                14_000_000L, 50_000_000L, 88_000_000L,
                150_000_000L, 300_000_000L, 500_000_000L, 1_000_000_000L
        };
        for (long boundary : boundaries) {
            IncomeTaxReport at = calc.calculate(boundary);
            IncomeTaxReport justAbove = calc.calculate(boundary + 1_000L);
            assertTrue(justAbove.nationalIncomeTax() >= at.nationalIncomeTax());
            assertEquals(at.appliedBracketIndex() + 1, justAbove.appliedBracketIndex());
        }
    }

    @Test
    void handlesZeroTaxableBaseGracefully() {
        IncomeTaxReport zero = KoreanIncomeTaxCalculator.standard().calculate(0L);
        assertEquals(0L, zero.nationalIncomeTax());
        assertEquals(0L, zero.localIncomeTax());
        assertEquals(0L, zero.totalTax());
        assertEquals(0, zero.appliedBracketIndex());
        assertEquals(0, BigDecimal.ZERO.compareTo(zero.effectiveRate()));
        assertTrue(zero.breakdown().isEmpty());
    }

    @Test
    void supportsCustomProgressiveBracketSchedule() {
        List<TaxBracket> customBrackets = List.of(
                new TaxBracket(0L, 20_000_000L, new BigDecimal("0.10"), 0L),
                new TaxBracket(20_000_000L, null, new BigDecimal("0.20"), 2_000_000L)
        );
        KoreanIncomeTaxCalculator custom = KoreanIncomeTaxCalculator.custom(customBrackets, new BigDecimal("0.05"));

        // 30,000,000 * 20% - 2,000,000 = 4,000,000; local (5%) = 200,000; total = 4,200,000
        IncomeTaxReport report = custom.calculate(30_000_000L);
        assertEquals(2, report.appliedBracketIndex());
        assertEquals(4_000_000L, report.nationalIncomeTax());
        assertEquals(200_000L, report.localIncomeTax());
        assertEquals(4_200_000L, report.totalTax());
        assertEquals(new BigDecimal("0.140000"), report.effectiveRate());
    }

    @Test
    void rejectsNegativeIncomeAndInvalidCustomBrackets() {
        assertThrows(IllegalArgumentException.class,
                () -> KoreanIncomeTaxCalculator.standard().calculate(-100L));
        assertThrows(IllegalArgumentException.class,
                () -> KoreanIncomeTaxCalculator.custom(List.of(), new BigDecimal("0.10")));
        // Non-contiguous gap
        assertThrows(IllegalArgumentException.class,
                () -> KoreanIncomeTaxCalculator.custom(List.of(
                        new TaxBracket(0L, 10_000L, new BigDecimal("0.10"), 0L),
                        new TaxBracket(20_000L, null, new BigDecimal("0.20"), 1_000L)
                ), new BigDecimal("0.10")));
        // Not open-ended top bracket
        assertThrows(IllegalArgumentException.class,
                () -> KoreanIncomeTaxCalculator.custom(List.of(
                        new TaxBracket(0L, 10_000L, new BigDecimal("0.10"), 0L)
                ), new BigDecimal("0.10")));
    }
}

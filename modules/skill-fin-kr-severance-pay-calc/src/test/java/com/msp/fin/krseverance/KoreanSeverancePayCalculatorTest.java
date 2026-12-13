package com.msp.fin.krseverance;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class KoreanSeverancePayCalculatorTest {

    @Test
    void exactOneYearEmploymentStandardCalculation() {
        // 2025-01-01 to 2026-01-01 = 365 days; 3-month period (2025-10-01..2026-01-01) = 92 days
        SeverancePayResult result = KoreanSeverancePayCalculator.calculate(
                LocalDate.of(2025, 1, 1),
                LocalDate.of(2026, 1, 1),
                9_200_000L,
                0L,
                0L,
                0L
        );

        assertTrue(result.eligible());
        assertEquals(365L, result.employmentDays());
        assertEquals(92, result.threeMonthDays());
        assertEquals(0, new BigDecimal("100000").compareTo(result.averageDailyWage()));
        assertFalse(result.ordinaryWageFloorApplied());
        // 100,000 * 30 * 365 / 365 = 3,000,000
        assertEquals(3_000_000L, result.severancePay());
    }

    @Test
    void proratesAnnualBonusAndUnusedLeaveByThreeTwelfths() {
        // 3-month wages = 9,000,000; annual bonus = 4,000,000; unused leave = 800,000
        // prorated = (4,000,000 + 800,000) * 3 / 12 = 1,200,000
        // totalIncluded = 10,200,000 over 90 days -> avgDailyWage = 113,333.333333
        // 730 days (2 years) -> 113,333.333333 * 30 * 730 / 365 = 6,800,000
        SeverancePayRequest req = new SeverancePayRequest(
                730L,
                new BigDecimal("9000000"),
                90,
                new BigDecimal("4000000"),
                new BigDecimal("800000"),
                BigDecimal.ZERO,
                RoundingMode.HALF_UP
        );
        SeverancePayResult result = KoreanSeverancePayCalculator.calculate(req);

        assertTrue(result.eligible());
        assertEquals(0, new BigDecimal("1200000").compareTo(result.proratedBonusAndLeave()));
        assertEquals(6_800_000L, result.severancePay());
    }

    @Test
    void appliesOrdinaryDailyWageFloorWhenHigherThanAverageDailyWage() {
        // avgDailyWage = 7,200,000 / 90 = 80,000; ordinaryDailyWage = 100,000 -> floor applies
        SeverancePayRequest req = new SeverancePayRequest(
                365L,
                new BigDecimal("7200000"),
                90,
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                new BigDecimal("100000"),
                RoundingMode.HALF_UP
        );
        SeverancePayResult result = KoreanSeverancePayCalculator.calculate(req);

        assertTrue(result.ordinaryWageFloorApplied());
        assertEquals(0, new BigDecimal("80000").compareTo(result.averageDailyWage()));
        assertEquals(0, new BigDecimal("100000").compareTo(result.appliedDailyWage()));
        assertEquals(3_000_000L, result.severancePay());
    }

    @Test
    void returnsZeroSeveranceWhenUnder365Days() {
        SeverancePayResult result = KoreanSeverancePayCalculator.calculate(
                LocalDate.of(2025, 1, 2),
                LocalDate.of(2026, 1, 1),
                9_000_000L,
                1_200_000L,
                0L,
                0L
        );

        assertFalse(result.eligible());
        assertEquals(364L, result.employmentDays());
        assertEquals(0L, result.severancePay());
        assertEquals(0, BigDecimal.ZERO.compareTo(result.rawSeverancePay()));
    }

    @Test
    void respectsConfiguredRoundingModeAndCalculatesThreeMonthDaysForLeapYear() {
        // 2024 is a leap year: 2024-02-01 to 2024-05-01 = 29 + 31 + 30 = 90 days
        assertEquals(90, KoreanSeverancePayCalculator.calculateThreeMonthDays(LocalDate.of(2024, 5, 1)));
        // Non-leap year: 2025-02-01 to 2025-05-01 = 28 + 31 + 30 = 89 days
        assertEquals(89, KoreanSeverancePayCalculator.calculateThreeMonthDays(LocalDate.of(2025, 5, 1)));

        // Verify DOWN vs HALF_UP rounding on non-integer result
        SeverancePayRequest floorReq = new SeverancePayRequest(
                400L, new BigDecimal("9100000"), 91, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, RoundingMode.DOWN
        );
        SeverancePayRequest halfUpReq = new SeverancePayRequest(
                400L, new BigDecimal("9100000"), 91, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, RoundingMode.HALF_UP
        );
        // 100,000 * 30 * 400 / 365 = 3,287,671.232877
        assertEquals(3_287_671L, KoreanSeverancePayCalculator.calculate(floorReq).severancePay());
        assertEquals(3_287_671L, KoreanSeverancePayCalculator.calculate(halfUpReq).severancePay());
    }

    @Test
    void rejectsInvalidInputs() {
        assertThrows(IllegalArgumentException.class, () -> SeverancePayRequest.ofDates(
                LocalDate.of(2026, 1, 2),
                LocalDate.of(2026, 1, 1),
                new BigDecimal("1000000"),
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                BigDecimal.ZERO,
                RoundingMode.HALF_UP
        ));
        assertThrows(IllegalArgumentException.class, () -> new SeverancePayRequest(
                365L, new BigDecimal("-1"), 90, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, RoundingMode.HALF_UP
        ));
        assertThrows(IllegalArgumentException.class, () -> new SeverancePayRequest(
                365L, new BigDecimal("1000000"), 0, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, RoundingMode.HALF_UP
        ));
    }
}

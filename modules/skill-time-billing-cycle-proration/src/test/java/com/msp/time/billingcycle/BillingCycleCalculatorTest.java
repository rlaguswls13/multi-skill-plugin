package com.msp.time.billingcycle;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class BillingCycleCalculatorTest {

    @Test
    void monthEndAnchorClampsToFeb28AndRestoresToMar31() {
        LocalDate anchor = LocalDate.of(2026, 1, 31); // 2026 is non-leap year

        assertEquals(LocalDate.of(2026, 1, 31), BillingCycleCalculator.billingDateForCycle(anchor, 0, BillingInterval.MONTHLY));
        assertEquals(LocalDate.of(2026, 2, 28), BillingCycleCalculator.billingDateForCycle(anchor, 1, BillingInterval.MONTHLY));
        assertEquals(LocalDate.of(2026, 3, 31), BillingCycleCalculator.billingDateForCycle(anchor, 2, BillingInterval.MONTHLY));
        assertEquals(LocalDate.of(2026, 4, 30), BillingCycleCalculator.billingDateForCycle(anchor, 3, BillingInterval.MONTHLY));
        assertEquals(LocalDate.of(2026, 5, 31), BillingCycleCalculator.billingDateForCycle(anchor, 4, BillingInterval.MONTHLY));
    }

    @Test
    void leapYearFeb29ClampingForMonthlyAndAnnual() {
        LocalDate jan31Leap = LocalDate.of(2024, 1, 31);
        assertEquals(LocalDate.of(2024, 2, 29), BillingCycleCalculator.billingDateForCycle(jan31Leap, 1, BillingInterval.MONTHLY));

        LocalDate feb29Anchor = LocalDate.of(2024, 2, 29);
        assertEquals(LocalDate.of(2025, 2, 28), BillingCycleCalculator.billingDateForCycle(feb29Anchor, 1, BillingInterval.ANNUAL));
        assertEquals(LocalDate.of(2028, 2, 29), BillingCycleCalculator.billingDateForCycle(feb29Anchor, 4, BillingInterval.ANNUAL));
    }

    @Test
    void resolvesCurrentBillingPeriodAccurately() {
        LocalDate anchor = LocalDate.of(2026, 1, 31);
        BillingPeriod period = BillingCycleCalculator.currentPeriod(anchor, LocalDate.of(2026, 3, 15), BillingInterval.MONTHLY);

        assertEquals(LocalDate.of(2026, 2, 28), period.startDate());
        assertEquals(LocalDate.of(2026, 3, 31), period.endDate());
        assertEquals(31, period.totalDays());
    }

    @Test
    void calculatesExactMidCycleUpgradeAndDowngradeProration() {
        // April 2026: 30-day cycle [2026-04-01, 2026-05-01)
        BillingPeriod period = BillingCycleCalculator.periodForCycle(LocalDate.of(2026, 4, 1), 0, BillingInterval.MONTHLY);
        assertEquals(30, period.totalDays());

        // Upgrade on April 16 -> 15 used, 15 remaining (ratio 0.5)
        // Old plan: $30.00 -> unused credit $15.00
        // New plan: $90.00 -> new charge $45.00
        // Net due: $30.00
        ProrationResult upgrade = BillingCycleCalculator.calculatePlanChange(
                new BigDecimal("30.00"),
                new BigDecimal("90.00"),
                period,
                LocalDate.of(2026, 4, 16),
                2
        );
        assertEquals(15, upgrade.usedDays());
        assertEquals(15, upgrade.remainingDays());
        assertEquals(new BigDecimal("0.5000000000"), upgrade.remainingRatio());
        assertEquals(new BigDecimal("15.00"), upgrade.unusedCredit());
        assertEquals(new BigDecimal("45.00"), upgrade.newPlanCharge());
        assertEquals(new BigDecimal("30.00"), upgrade.netAmountDue());

        // Downgrade in KRW (scale 0): 100,000 -> 40,000 with 10 of 30 days remaining -> net -20,000
        ProrationResult downgrade = BillingCycleCalculator.calculatePlanChange(
                new BigDecimal("100000"),
                new BigDecimal("40000"),
                period,
                LocalDate.of(2026, 4, 21),
                0
        );
        assertEquals(new BigDecimal("-20000"), downgrade.netAmountDue());
    }

    @Test
    void rejectsOutOfBoundsDatesAndNegativeInputs() {
        BillingPeriod period = BillingCycleCalculator.periodForCycle(LocalDate.of(2026, 4, 1), 0, BillingInterval.MONTHLY);

        assertThrows(IllegalArgumentException.class, () ->
                BillingCycleCalculator.proratedAmount(new BigDecimal("50.00"), period, LocalDate.of(2026, 3, 31), 2));
        assertThrows(IllegalArgumentException.class, () ->
                BillingCycleCalculator.proratedAmount(new BigDecimal("-10.00"), period, LocalDate.of(2026, 4, 10), 2));
        assertThrows(IllegalArgumentException.class, () ->
                BillingCycleCalculator.currentPeriod(LocalDate.of(2026, 4, 1), LocalDate.of(2026, 3, 15), BillingInterval.MONTHLY));
        assertThrows(IllegalArgumentException.class, () ->
                BillingCycleCalculator.billingDateForCycle(LocalDate.of(2026, 4, 1), -1, BillingInterval.MONTHLY));
    }
}

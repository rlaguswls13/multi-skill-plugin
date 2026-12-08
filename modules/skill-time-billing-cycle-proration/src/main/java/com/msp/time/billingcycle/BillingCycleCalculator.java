package com.msp.time.billingcycle;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.Objects;

/**
 * Calculates subscription billing anchor dates (with proper month-end clamping such as
 * Jan 31 -> Feb 28/29 -> Mar 31) and exact {@link BigDecimal} daily proration amounts.
 */
public final class BillingCycleCalculator {

    private static final int RATIO_SCALE = 10;

    private BillingCycleCalculator() {
    }

    /**
     * Computes the billing date for {@code cycleIndex} (0 = anchorDate, 1 = first renewal, etc.),
     * always anchoring to {@code anchorDate}'s day-of-month and clamping to the target month's length.
     */
    public static LocalDate billingDateForCycle(LocalDate anchorDate, int cycleIndex, BillingInterval interval) {
        Objects.requireNonNull(anchorDate, "anchorDate must not be null");
        Objects.requireNonNull(interval, "interval must not be null");
        if (cycleIndex < 0) {
            throw new IllegalArgumentException("cycleIndex must not be negative: " + cycleIndex);
        }
        YearMonth targetYm = YearMonth.from(anchorDate).plusMonths((long) cycleIndex * interval.months());
        int clampedDay = Math.min(anchorDate.getDayOfMonth(), targetYm.lengthOfMonth());
        return targetYm.atDay(clampedDay);
    }

    /**
     * Returns the billing period {@code [cycleStart, nextCycleStart)} for the given {@code cycleIndex}.
     */
    public static BillingPeriod periodForCycle(LocalDate anchorDate, int cycleIndex, BillingInterval interval) {
        LocalDate start = billingDateForCycle(anchorDate, cycleIndex, interval);
        LocalDate end = billingDateForCycle(anchorDate, cycleIndex + 1, interval);
        return new BillingPeriod(start, end);
    }

    /**
     * Finds the active {@link BillingPeriod} containing {@code asOfDate}.
     */
    public static BillingPeriod currentPeriod(LocalDate anchorDate, LocalDate asOfDate, BillingInterval interval) {
        Objects.requireNonNull(anchorDate, "anchorDate must not be null");
        Objects.requireNonNull(asOfDate, "asOfDate must not be null");
        Objects.requireNonNull(interval, "interval must not be null");
        if (asOfDate.isBefore(anchorDate)) {
            throw new IllegalArgumentException("asOfDate must not be before anchorDate");
        }

        long monthsDiff = ChronoUnit.MONTHS.between(YearMonth.from(anchorDate), YearMonth.from(asOfDate));
        int estimatedCycle = (int) Math.max(0, monthsDiff / interval.months() - 1);

        for (int cycle = estimatedCycle; ; cycle++) {
            BillingPeriod period = periodForCycle(anchorDate, cycle, interval);
            if (period.contains(asOfDate)) {
                return period;
            }
            if (period.startDate().isAfter(asOfDate)) {
                throw new IllegalStateException("Failed to resolve billing period for " + asOfDate);
            }
        }
    }

    /**
     * Calculates the exact remaining ratio {@code remainingDays / totalDays} at scale 10 (HALF_UP).
     */
    public static BigDecimal remainingRatio(BillingPeriod period, LocalDate changeDate) {
        Objects.requireNonNull(period, "period must not be null");
        Objects.requireNonNull(changeDate, "changeDate must not be null");
        validateChangeDate(period, changeDate);

        long remainingDays = ChronoUnit.DAYS.between(changeDate, period.endDate());
        return BigDecimal.valueOf(remainingDays)
                .divide(BigDecimal.valueOf(period.totalDays()), RATIO_SCALE, RoundingMode.HALF_UP);
    }

    /**
     * Computes the exact prorated amount for the remaining days of {@code period} starting on {@code changeDate}.
     * Multiplies before dividing to minimize intermediate rounding error.
     */
    public static BigDecimal proratedAmount(
            BigDecimal fullPeriodPrice,
            BillingPeriod period,
            LocalDate changeDate,
            int currencyScale
    ) {
        Objects.requireNonNull(fullPeriodPrice, "fullPeriodPrice must not be null");
        Objects.requireNonNull(period, "period must not be null");
        Objects.requireNonNull(changeDate, "changeDate must not be null");
        if (fullPeriodPrice.signum() < 0) {
            throw new IllegalArgumentException("fullPeriodPrice must not be negative");
        }
        if (currencyScale < 0) {
            throw new IllegalArgumentException("currencyScale must not be negative");
        }
        validateChangeDate(period, changeDate);

        long remainingDays = ChronoUnit.DAYS.between(changeDate, period.endDate());
        long totalDays = period.totalDays();

        return fullPeriodPrice
                .multiply(BigDecimal.valueOf(remainingDays))
                .divide(BigDecimal.valueOf(totalDays), currencyScale, RoundingMode.HALF_UP);
    }

    /**
     * Calculates mid-cycle plan upgrade/downgrade proration with unused credit and net amount due.
     */
    public static ProrationResult calculatePlanChange(
            BigDecimal oldPlanPrice,
            BigDecimal newPlanPrice,
            BillingPeriod period,
            LocalDate changeDate,
            int currencyScale
    ) {
        Objects.requireNonNull(oldPlanPrice, "oldPlanPrice must not be null");
        Objects.requireNonNull(newPlanPrice, "newPlanPrice must not be null");
        Objects.requireNonNull(period, "period must not be null");
        Objects.requireNonNull(changeDate, "changeDate must not be null");
        validateChangeDate(period, changeDate);

        long totalDays = period.totalDays();
        long usedDays = ChronoUnit.DAYS.between(period.startDate(), changeDate);
        long remainingDays = ChronoUnit.DAYS.between(changeDate, period.endDate());
        BigDecimal ratio = remainingRatio(period, changeDate);

        BigDecimal unusedCredit = proratedAmount(oldPlanPrice, period, changeDate, currencyScale);
        BigDecimal newPlanCharge = proratedAmount(newPlanPrice, period, changeDate, currencyScale);
        BigDecimal netDue = newPlanCharge.subtract(unusedCredit);

        return new ProrationResult(
                period,
                changeDate,
                totalDays,
                usedDays,
                remainingDays,
                ratio,
                unusedCredit,
                newPlanCharge,
                netDue
        );
    }

    private static void validateChangeDate(BillingPeriod period, LocalDate changeDate) {
        if (changeDate.isBefore(period.startDate()) || changeDate.isAfter(period.endDate())) {
            throw new IllegalArgumentException(
                    "changeDate " + changeDate + " must fall within [" + period.startDate() + ", " + period.endDate() + "]");
        }
    }
}

package com.msp.starter.cronsched;

import com.msp.time.billingcycle.BillingCycleCalculator;
import com.msp.time.billingcycle.BillingInterval;
import com.msp.time.billingcycle.BillingPeriod;
import com.msp.time.billingcycle.ProrationResult;
import com.msp.time.errorbudget.BurnRateSeverity;
import com.msp.time.errorbudget.ErrorBudgetReport;
import com.msp.time.errorbudget.MultiWindowBurnRateAlert;
import com.msp.time.errorbudget.SloErrorBudgetCalculator;
import com.msp.time.hlc.HlcTimestamp;
import com.msp.time.hlc.HybridLogicalClock;
import com.msp.time.humanduration.DurationFormatStyle;
import com.msp.time.humanduration.HumanDurationParser;
import com.msp.time.slatimer.SlaBreachStatus;
import com.msp.time.slatimer.WorkingHoursSchedule;
import com.msp.time.slatimer.WorkingHoursSlaTimer;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Optional;

/**
 * Unified Facade Kit for {@code starter-cron-scheduling} (Group G09: Scheduling, Calendar, Timezone & SLA).
 */
public final class CronSchedulingKit {

    private CronSchedulingKit() {
    }

    // --- 1. Working-Hours SLA Timer ---

    public static WorkingHoursSlaTimer slaTimer(WorkingHoursSchedule schedule) {
        return new WorkingHoursSlaTimer(schedule);
    }

    public static WorkingHoursSlaTimer standardSlaTimer(ZoneId zoneId) {
        return new WorkingHoursSlaTimer(WorkingHoursSchedule.standardNineToSix(zoneId));
    }

    public static ZonedDateTime calculateSlaDeadline(
            WorkingHoursSchedule schedule,
            ZonedDateTime start,
            Duration slaDuration
    ) {
        return new WorkingHoursSlaTimer(schedule).calculateDeadline(start, slaDuration);
    }

    public static Duration elapsedBusinessDuration(
            WorkingHoursSchedule schedule,
            ZonedDateTime start,
            ZonedDateTime end
    ) {
        return new WorkingHoursSlaTimer(schedule).elapsedBusinessDuration(start, end);
    }

    public static SlaBreachStatus evaluateSla(
            WorkingHoursSchedule schedule,
            ZonedDateTime start,
            ZonedDateTime now,
            Duration slaTarget
    ) {
        return new WorkingHoursSlaTimer(schedule).evaluate(start, now, slaTarget);
    }

    // --- 2. Human-Readable Duration Parser & Formatter ---

    public static Duration parseDuration(String input) {
        return HumanDurationParser.parse(input);
    }

    public static Optional<Duration> tryParseDuration(String input) {
        return HumanDurationParser.tryParse(input);
    }

    public static String formatDurationCompact(Duration duration) {
        return HumanDurationParser.formatCompact(duration);
    }

    public static String formatDurationVerbose(Duration duration) {
        return HumanDurationParser.formatVerbose(duration);
    }

    public static String formatDuration(Duration duration, DurationFormatStyle style) {
        return HumanDurationParser.format(duration, style);
    }

    // --- 3. Distributed Hybrid Logical Clock (HLC) ---

    public static HybridLogicalClock createHlc(String nodeId) {
        return new HybridLogicalClock(nodeId);
    }

    public static HybridLogicalClock createHlc(String nodeId, Clock clock, long maxDriftMs) {
        return new HybridLogicalClock(nodeId, clock, maxDriftMs);
    }

    public static String encodeHlcHex(HlcTimestamp timestamp) {
        return timestamp.toCompactHex();
    }

    public static HlcTimestamp decodeHlcHex(String compactHex) {
        return HlcTimestamp.fromCompactHex(compactHex);
    }

    // --- 4. Subscription Billing Cycle & Proration ---

    public static LocalDate billingDateForCycle(LocalDate anchorDate, int cycleIndex, BillingInterval interval) {
        return BillingCycleCalculator.billingDateForCycle(anchorDate, cycleIndex, interval);
    }

    public static BillingPeriod billingPeriod(LocalDate anchorDate, int cycleIndex, BillingInterval interval) {
        return BillingCycleCalculator.periodForCycle(anchorDate, cycleIndex, interval);
    }

    public static BillingPeriod currentBillingPeriod(LocalDate anchorDate, LocalDate asOfDate, BillingInterval interval) {
        return BillingCycleCalculator.currentPeriod(anchorDate, asOfDate, interval);
    }

    public static BigDecimal prorateAmount(
            BigDecimal fullPeriodPrice,
            BillingPeriod period,
            LocalDate changeDate,
            int currencyScale
    ) {
        return BillingCycleCalculator.proratedAmount(fullPeriodPrice, period, changeDate, currencyScale);
    }

    public static ProrationResult calculatePlanChange(
            BigDecimal oldPlanPrice,
            BigDecimal newPlanPrice,
            BillingPeriod period,
            LocalDate changeDate,
            int currencyScale
    ) {
        return BillingCycleCalculator.calculatePlanChange(oldPlanPrice, newPlanPrice, period, changeDate, currencyScale);
    }

    // --- 5. SLO Error Budget & Burn Rate ---

    public static Duration allowedDowntime(double sloTargetPercent, Duration window) {
        return SloErrorBudgetCalculator.allowedDowntime(sloTargetPercent, window);
    }

    public static ErrorBudgetReport evaluateErrorBudget(
            double sloTargetPercent,
            Duration window,
            Duration consumedDowntime
    ) {
        return SloErrorBudgetCalculator.evaluateTimeBased(sloTargetPercent, window, consumedDowntime);
    }

    public static double calculateBurnRate(double sloTargetPercent, double observedErrorRate) {
        return SloErrorBudgetCalculator.calculateBurnRate(sloTargetPercent, observedErrorRate);
    }

    public static double calculateBurnRate(double sloTargetPercent, long totalRequests, long failedRequests) {
        return SloErrorBudgetCalculator.calculateBurnRateFromCounts(sloTargetPercent, totalRequests, failedRequests);
    }

    public static MultiWindowBurnRateAlert evaluateFastBurn(
            double sloTargetPercent,
            Duration sloWindow,
            double shortWindow5mErrorRate,
            double longWindow1hErrorRate
    ) {
        return SloErrorBudgetCalculator.evaluateFastBurn(
                sloTargetPercent, sloWindow, shortWindow5mErrorRate, longWindow1hErrorRate);
    }

    public static MultiWindowBurnRateAlert evaluateSlowBurn(
            double sloTargetPercent,
            Duration sloWindow,
            double shortWindow30mErrorRate,
            double longWindow6hErrorRate
    ) {
        return SloErrorBudgetCalculator.evaluateSlowBurn(
                sloTargetPercent, sloWindow, shortWindow30mErrorRate, longWindow6hErrorRate);
    }

    public static MultiWindowBurnRateAlert evaluateMultiWindowBurn(
            double sloTargetPercent,
            Duration sloWindow,
            double shortWindowErrorRate,
            double longWindowErrorRate,
            double threshold,
            BurnRateSeverity severity
    ) {
        return SloErrorBudgetCalculator.evaluateMultiWindow(
                sloTargetPercent, sloWindow, shortWindowErrorRate, longWindowErrorRate, threshold, severity);
    }

    public static Optional<Duration> estimateTimeToExhaustion(Duration sloWindow, double burnRate) {
        return SloErrorBudgetCalculator.estimateTimeToExhaustion(sloWindow, burnRate);
    }
}

package com.msp.starter.cronsched;

import com.msp.time.awsschedule.AwsScheduleExpression;
import com.msp.time.awsschedule.ValidationResult;
import com.msp.time.billingcycle.BillingCycleCalculator;
import com.msp.time.billingcycle.BillingInterval;
import com.msp.time.billingcycle.BillingPeriod;
import com.msp.time.billingcycle.ProrationResult;
import com.msp.time.cronconflict.ConflictWindow;
import com.msp.time.cronconflict.CronConflictWindowFinder;
import com.msp.time.cronconflict.ScheduledExecution;
import com.msp.time.dstsafecron.DstEventKind;
import com.msp.time.dstsafecron.DstResolution;
import com.msp.time.dstsafecron.DstSafeScheduleCalculator;
import com.msp.time.dstsafecron.GapPolicy;
import com.msp.time.dstsafecron.OverlapPolicy;
import com.msp.time.errorbudget.BurnRateSeverity;
import com.msp.time.errorbudget.ErrorBudgetReport;
import com.msp.time.errorbudget.MultiWindowBurnRateAlert;
import com.msp.time.errorbudget.SloErrorBudgetCalculator;
import com.msp.time.hlc.HlcTimestamp;
import com.msp.time.hlc.HybridLogicalClock;
import com.msp.time.humanduration.DurationFormatStyle;
import com.msp.time.humanduration.HumanDurationParser;
import com.msp.time.quartzcron.QuartzCronExpression;
import com.msp.time.slatimer.SlaBreachStatus;
import com.msp.time.slatimer.WorkingHoursSchedule;
import com.msp.time.slatimer.WorkingHoursSlaTimer;
import com.msp.time.systemdcal.SystemdCalendarExpression;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Map;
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

    // --- 6. Quartz 6/7-Field Cron Parser ---

    public static QuartzCronExpression parseQuartzCron(String expression) {
        return QuartzCronExpression.parse(expression);
    }

    public static Optional<ZonedDateTime> nextQuartzExecution(String expression, ZonedDateTime after) {
        return QuartzCronExpression.parse(expression).nextExecution(after);
    }

    public static List<ZonedDateTime> nextQuartzExecutions(String expression, ZonedDateTime after, int count) {
        return QuartzCronExpression.parse(expression).nextExecutions(after, count);
    }

    // --- 7. AWS EventBridge Rate & Cron Schedule ---

    public static AwsScheduleExpression parseAwsSchedule(String expression) {
        return AwsScheduleExpression.parse(expression);
    }

    public static ValidationResult validateAwsSchedule(String expression) {
        return AwsScheduleExpression.validate(expression);
    }

    public static List<ZonedDateTime> nextAwsExecutions(String expression, ZonedDateTime after, int count) {
        return AwsScheduleExpression.parse(expression).nextExecutions(after, count);
    }

    // --- 8. systemd OnCalendar Expression ---

    public static SystemdCalendarExpression parseSystemdCalendar(String expression) {
        return SystemdCalendarExpression.parse(expression);
    }

    public static Optional<ZonedDateTime> nextSystemdExecution(String expression, ZonedDateTime after) {
        return SystemdCalendarExpression.parse(expression).nextExecution(after);
    }

    public static List<ZonedDateTime> nextSystemdExecutions(String expression, ZonedDateTime after, int count) {
        return SystemdCalendarExpression.parse(expression).nextExecutions(after, count);
    }

    // --- 9. Multi-Job Schedule Conflict Window Finder ---

    public static List<ConflictWindow> findScheduleConflicts(
            List<ScheduledExecution> executions,
            Duration overlapRadius,
            int minConcurrentJobs
    ) {
        return CronConflictWindowFinder.findConflicts(executions, overlapRadius, minConcurrentJobs);
    }

    public static List<ConflictWindow> findScheduleConflicts(
            Map<String, List<Instant>> jobSchedules,
            Duration overlapRadius,
            int minConcurrentJobs
    ) {
        return CronConflictWindowFinder.findConflictsFromJobMap(jobSchedules, overlapRadius, minConcurrentJobs);
    }

    public static Optional<ConflictWindow> findWorstScheduleConflict(
            List<ScheduledExecution> executions,
            Duration overlapRadius,
            int minConcurrentJobs
    ) {
        return CronConflictWindowFinder.findWorstConflict(executions, overlapRadius, minConcurrentJobs);
    }

    // --- 10. DST-Safe Zoned Schedule Calculator ---

    public static DstEventKind classifyDst(LocalDateTime localDateTime, ZoneId zoneId) {
        return DstSafeScheduleCalculator.classify(localDateTime, zoneId);
    }

    public static DstResolution resolveDstSafe(
            LocalDateTime localDateTime,
            ZoneId zoneId,
            GapPolicy gapPolicy,
            OverlapPolicy overlapPolicy
    ) {
        return DstSafeScheduleCalculator.resolve(localDateTime, zoneId, gapPolicy, overlapPolicy);
    }

    public static List<ZonedDateTime> nextDstSafeDailyExecutions(
            ZonedDateTime after,
            LocalTime targetLocalTime,
            ZoneId zoneId,
            int count,
            GapPolicy gapPolicy,
            OverlapPolicy overlapPolicy
    ) {
        return DstSafeScheduleCalculator.nextDailyExecutions(
                after, targetLocalTime, zoneId, count, gapPolicy, overlapPolicy);
    }

    public static List<ZonedDateTime> nextDstSafeWeeklyExecutions(
            ZonedDateTime after,
            DayOfWeek dayOfWeek,
            LocalTime targetLocalTime,
            ZoneId zoneId,
            int count,
            GapPolicy gapPolicy,
            OverlapPolicy overlapPolicy
    ) {
        return DstSafeScheduleCalculator.nextWeeklyExecutions(
                after, dayOfWeek, targetLocalTime, zoneId, count, gapPolicy, overlapPolicy);
    }
}

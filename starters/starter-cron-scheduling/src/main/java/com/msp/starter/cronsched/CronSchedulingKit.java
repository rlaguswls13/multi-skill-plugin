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
import com.msp.time.freebusy.FreeBusySlotFinder;
import com.msp.time.freebusy.SlotSearchRequest;
import com.msp.time.freebusy.TimeSlot;
import com.msp.time.hlc.HlcTimestamp;
import com.msp.time.hlc.HybridLogicalClock;
import com.msp.time.humanduration.DurationFormatStyle;
import com.msp.time.humanduration.HumanDurationParser;
import com.msp.time.ical.IcalCalendar;
import com.msp.time.ical.IcalCodec;
import com.msp.time.intervaltree.IntervalTree;
import com.msp.time.intervaltree.TimeInterval;
import com.msp.time.quartzcron.QuartzCronExpression;
import com.msp.time.rrule.RRule;
import com.msp.time.rrule.RRuleExpander;
import com.msp.time.shiftroster.RosterPlan;
import com.msp.time.shiftroster.ShiftOverride;
import com.msp.time.shiftroster.ShiftRotationScheduler;
import com.msp.time.shiftroster.ShiftType;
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
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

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

    // --- 11. RFC 5545 iCalendar (.ics) VEVENT / VALARM Codec ---

    public static IcalCalendar parseIcal(String icsContent) {
        return IcalCodec.parse(icsContent);
    }

    public static String writeIcal(IcalCalendar calendar) {
        return IcalCodec.write(calendar);
    }

    // --- 12. RRULE + EXDATE + RDATE Recurrence Expander ---

    public static RRule parseRRule(String expression) {
        return RRule.parse(expression);
    }

    public static List<ZonedDateTime> expandRRule(
            ZonedDateTime dtStart,
            String rruleExpression,
            Collection<ZonedDateTime> rDates,
            Collection<ZonedDateTime> exDates,
            ZonedDateTime rangeStart,
            ZonedDateTime rangeEnd,
            int maxOccurrences
    ) {
        return RRuleExpander.expand(dtStart, rruleExpression, rDates, exDates, rangeStart, rangeEnd, maxOccurrences);
    }

    // --- 13. Balanced Interval Tree Overlap Engine ---

    public static <T> IntervalTree<T> createIntervalTree() {
        return new IntervalTree<>();
    }

    public static <T> IntervalTree<T> createIntervalTree(Collection<TimeInterval<T>> intervals) {
        IntervalTree<T> tree = new IntervalTree<>();
        tree.insertAll(intervals);
        return tree;
    }

    // --- 14. Multi-Attendee Free/Busy Meeting Slot Finder ---

    public static List<TimeSlot> findAvailableMeetingWindows(SlotSearchRequest request) {
        return FreeBusySlotFinder.findAvailableWindows(request);
    }

    public static List<TimeSlot> findCandidateMeetingSlots(SlotSearchRequest request) {
        return FreeBusySlotFinder.findCandidateSlots(request);
    }

    // --- 15. Shift Rotation & On-Call Roster Scheduler ---

    public static RosterPlan generateShiftRoster(
            LocalDate startDate,
            LocalDate endDate,
            List<String> members,
            List<ShiftType> cyclePattern,
            int staggerOffset,
            List<ShiftOverride> overrides
    ) {
        return ShiftRotationScheduler.generateShiftRoster(
                startDate, endDate, members, cyclePattern, staggerOffset, overrides);
    }

    public static RosterPlan generateOnCallRotation(
            LocalDate startDate,
            LocalDate endDate,
            List<String> members,
            int rotationDays,
            Map<String, Set<LocalDate>> ptoDatesByMember,
            ShiftType onCallShift
    ) {
        return ShiftRotationScheduler.generateOnCallRotation(
                startDate, endDate, members, rotationDays, ptoDatesByMember, onCallShift);
    }

    // --- 16. Escalation Policy Timer (Batch 4) ---

    public static com.msp.time.escalation.EscalationPolicyTimer escalationTimer(
            List<com.msp.time.escalation.EscalationPolicyTimer.EscalationTier> tiers) {
        return new com.msp.time.escalation.EscalationPolicyTimer(tiers);
    }

    // --- 17. Global Holiday Rule Engine (Batch 4) ---

    public static com.msp.time.globalholiday.GlobalHolidayRuleEngine usFederalHolidays() {
        return com.msp.time.globalholiday.GlobalHolidayRuleEngine.usFederalPreset();
    }

    // --- 18. Korean 60-Year Sexagenary Ganji Calculator (Batch 4) ---

    public static com.msp.time.ganji.SexagenaryGanjiCalculator.GanjiYear ganjiOfYear(int year) {
        return com.msp.time.ganji.SexagenaryGanjiCalculator.ofYear(year);
    }

    // --- 19. Korean Statutory Man-Age Calculator (Batch 4) ---

    public static com.msp.time.krage.KoreanAgeCalculator.AgeBreakdown koreanAge(LocalDate birthDate, LocalDate refDate) {
        return com.msp.time.krage.KoreanAgeCalculator.calculate(birthDate, refDate);
    }

    // --- 20. SaaS Trial & Grace Period Tracker (Batch 4) ---

    public static com.msp.time.trialgrace.TrialGracePeriodTracker trialGraceTracker(
            Duration trialDuration, Duration graceDuration) {
        return new com.msp.time.trialgrace.TrialGracePeriodTracker(trialDuration, graceDuration);
    }

    // --- 21. ISO-8601 Interval Codec (Batch 5) ---

    public static com.msp.time.isointerval.Iso8601IntervalCodec.TimeInterval parseIsoInterval(String iso) {
        return com.msp.time.isointerval.Iso8601IntervalCodec.parse(iso);
    }

    // --- 22. Epoch Unit Auto-Detector (Batch 5) ---

    public static com.msp.time.epochunit.EpochUnitDetector.DetectedEpoch detectEpochUnit(long rawTimestamp) {
        return com.msp.time.epochunit.EpochUnitDetector.toInstant(rawTimestamp);
    }

    // --- 23. Lamport & Vector Clock (Batch 5) ---

    public static com.msp.time.logicalclock.LamportVectorClock.VectorClock emptyVectorClock() {
        return com.msp.time.logicalclock.LamportVectorClock.VectorClock.empty();
    }

    // --- 24. RFC 4330 SNTP Packet Codec (Batch 5) ---

    public static byte[] encodeSntpRequest(Instant transmitTime) {
        return com.msp.time.sntp.SntpPacketCodec.encodeClientRequest(transmitTime);
    }

    public static com.msp.time.sntp.SntpPacketCodec.SntpPacket decodeSntpPacket(byte[] raw) {
        return com.msp.time.sntp.SntpPacketCodec.decode(raw);
    }

    // --- 25. Monotonic Clock Abstraction (Batch 5) ---

    public static com.msp.time.monotonic.MonotonicClock.Fake fakeMonotonicClock(long initialNanos) {
        return com.msp.time.monotonic.MonotonicClock.fake(initialNanos);
    }

    // --- 26. Sliding Calendar Bucket (Batch 6) ---

    public static com.msp.time.calbucket.SlidingCalendarBucket.Bucket calendarBucketOf(
            Instant instant, ZoneId zone, com.msp.time.calbucket.SlidingCalendarBucket.Granularity granularity) {
        return com.msp.time.calbucket.SlidingCalendarBucket.bucketOf(instant, zone, granularity);
    }

    // --- 27. GFS Retention Tier Policy (Batch 6) ---

    public static com.msp.time.retention.RetentionTierPolicy retentionTierPolicy(
            int keepDaily, int keepWeekly, int keepMonthly, ZoneId zone) {
        return new com.msp.time.retention.RetentionTierPolicy(keepDaily, keepWeekly, keepMonthly, zone);
    }

    // --- 28. Deadline Budget Splitter (Batch 6) ---

    public static Map<String, Duration> splitDeadlineBudget(
            Duration totalRemaining, Duration reserve,
            List<com.msp.time.budgetsplit.DeadlineBudgetSplitter.HopSpec> hops) {
        return com.msp.time.budgetsplit.DeadlineBudgetSplitter.split(totalRemaining, reserve, hops);
    }

    // --- 29. Maintenance Window Planner (Batch 6) ---

    public static com.msp.time.maintwindow.MaintenanceWindowPlanner maintenanceWindowPlanner(
            com.msp.time.maintwindow.MaintenanceWindowPlanner.WindowSpec spec, Set<LocalDate> blackoutDates) {
        return new com.msp.time.maintwindow.MaintenanceWindowPlanner(spec, blackoutDates);
    }

    // --- 30. Countdown Milestone Tracker (Batch 6) ---

    public static com.msp.time.milestone.CountdownMilestoneTracker milestoneTracker(
            java.time.Clock clock, Duration dueSoonThreshold) {
        return new com.msp.time.milestone.CountdownMilestoneTracker(clock, dueSoonThreshold);
    }

    // --- 31. ISO-8601 Workweek Calculator (Batch 7) ---

    public static com.msp.time.isoweek.Iso8601WorkweekCalculator.IsoWeekDate isoWeekDate(LocalDate date) {
        return com.msp.time.isoweek.Iso8601WorkweekCalculator.fromLocalDate(date);
    }

    // --- 32. Fiscal 4-4-5 Calendar (Batch 7) ---

    public static com.msp.time.fiscal445.FiscalQuarter445Calendar fiscal445Calendar(
            int baseFiscalYear, LocalDate start, com.msp.time.fiscal445.FiscalQuarter445Calendar.Pattern pattern) {
        return new com.msp.time.fiscal445.FiscalQuarter445Calendar(baseFiscalYear, start, pattern);
    }

    // --- 33. KRX/NYSE Market Trading Hours (Batch 7) ---

    public static com.msp.time.market.MarketTradingHoursCalculator.Session marketSession(
            com.msp.time.market.MarketTradingHoursCalculator.Market market, Instant instant, Set<LocalDate> holidays) {
        return com.msp.time.market.MarketTradingHoursCalculator.classify(market, instant, holidays);
    }

    // --- 34. Solar Sunrise/Sunset Calculator (Batch 7) ---

    public static com.msp.time.solar.SunriseSunsetSolarCalc.SolarTimes solarTimes(double lat, double lon, LocalDate date) {
        return com.msp.time.solar.SunriseSunsetSolarCalc.calculate(lat, lon, date);
    }

    // --- 35. Moon Phase Calculator (Batch 7) ---

    public static com.msp.time.moon.MoonPhaseCalculator.LunarInfo moonPhase(LocalDate utcDate) {
        return com.msp.time.moon.MoonPhaseCalculator.calculate(utcDate);
    }

    // --- 36–40. Batch 8 Expansion ---

    public static Optional<ZoneId> resolveTimezoneAbbreviation(String abbreviation, String regionHint) {
        return com.msp.time.tzabbr.TimezoneAbbreviationMap.resolve(abbreviation, regionHint);
    }

    public static List<com.msp.time.dstaudit.DstTransitionAuditor.TransitionEvent> auditDstTransitions(ZoneId zoneId, int year) {
        return com.msp.time.dstaudit.DstTransitionAuditor.auditYear(zoneId, year);
    }

    public static LocalDate parseFuzzyDate(String raw) {
        return com.msp.time.fuzzydate.FuzzyDateParserMulti.parse(raw);
    }

    public static LocalDate resolveRelativeDate(String expression, LocalDate baseDate) {
        return com.msp.time.relexpr.RelativeDateExpressionParser.resolve(expression, baseDate);
    }

    public static com.msp.time.laptimer.StopwatchLapPercentile newLapStopwatch(java.util.function.LongSupplier nanoClock) {
        return new com.msp.time.laptimer.StopwatchLapPercentile(nanoClock);
    }

    // --- 41–45. Batch 9 Expansion ---

    public static com.msp.time.canarysched.CanaryRolloutScheduler newCanaryRolloutScheduler(
            List<com.msp.time.canarysched.CanaryRolloutScheduler.Stage> stages) {
        return new com.msp.time.canarysched.CanaryRolloutScheduler(stages);
    }

    public static com.msp.time.reliability.MtbfMttrCalculator.ReliabilityMetrics calculateMtbfMttr(
            Duration observationWindow, List<com.msp.time.reliability.MtbfMttrCalculator.Outage> outages) {
        return com.msp.time.reliability.MtbfMttrCalculator.calculate(observationWindow, outages);
    }

    public static com.msp.time.watermark.StreamWatermarkTracker newWatermarkTracker(Duration maxOutOfOrderness) {
        return new com.msp.time.watermark.StreamWatermarkTracker(maxOutOfOrderness);
    }

    public static List<com.msp.time.sessionwin.SessionWindowMerger.SessionWindow> mergeSessionWindows(
            List<Instant> eventTimestamps, Duration inactivityGap) {
        return com.msp.time.sessionwin.SessionWindowMerger.merge(eventTimestamps, inactivityGap);
    }

    public static com.msp.time.tumblingwin.TumblingHoppingWindowAssigner.TimeWindow assignTumblingWindow(
            Instant eventTime, Duration windowSize) {
        return com.msp.time.tumblingwin.TumblingHoppingWindowAssigner.assignTumbling(eventTime, windowSize);
    }

    // --- 46–50. Batch 10 Expansion ---

    public static com.msp.time.rampup.RateScheduleRampUp newRateRampUp(
            double startRate, double targetRate, Duration duration,
            com.msp.time.rampup.RateScheduleRampUp.Curve curve, int steps) {
        return new com.msp.time.rampup.RateScheduleRampUp(startRate, targetRate, duration, curve, steps);
    }

    public static String compressCron5(String cron5) {
        return com.msp.time.croncomp.CronExpressionCompressor.compressCron5(cron5);
    }

    public static String redactBirthDate(
            LocalDate birthDate, com.msp.time.datemask.BirthDateMaskRedactor.Policy policy, LocalDate refDate) {
        return com.msp.time.datemask.BirthDateMaskRedactor.redact(birthDate, policy, refDate);
    }

    public static com.msp.time.overtime.PayrollOvertimeSplitter.ShiftBreakdown splitPayrollShift(
            LocalDateTime start, LocalDateTime end, int regularLimitMins, boolean holiday) {
        return com.msp.time.overtime.PayrollOvertimeSplitter.splitShift(start, end, regularLimitMins, holiday);
    }

    public static com.msp.time.apptremind.AppointmentReminderQueue newAppointmentReminderQueue() {
        return new com.msp.time.apptremind.AppointmentReminderQueue();
    }
}

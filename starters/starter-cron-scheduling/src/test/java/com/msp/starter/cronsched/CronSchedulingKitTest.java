package com.msp.starter.cronsched;

import com.msp.time.awsschedule.AwsScheduleType;
import com.msp.time.awsschedule.ValidationResult;
import com.msp.time.billingcycle.BillingInterval;
import com.msp.time.billingcycle.BillingPeriod;
import com.msp.time.billingcycle.ProrationResult;
import com.msp.time.cronconflict.ConflictWindow;
import com.msp.time.cronconflict.ScheduledExecution;
import com.msp.time.dstsafecron.DstEventKind;
import com.msp.time.dstsafecron.DstResolution;
import com.msp.time.dstsafecron.GapPolicy;
import com.msp.time.dstsafecron.OverlapPolicy;
import com.msp.time.errorbudget.BurnRateSeverity;
import com.msp.time.errorbudget.ErrorBudgetReport;
import com.msp.time.errorbudget.MultiWindowBurnRateAlert;
import com.msp.time.freebusy.AttendeeCalendar;
import com.msp.time.freebusy.SlotSearchRequest;
import com.msp.time.freebusy.TimeSlot;
import com.msp.time.freebusy.WorkingWindow;
import com.msp.time.hlc.HlcTimestamp;
import com.msp.time.hlc.HybridLogicalClock;
import com.msp.time.humanduration.DurationFormatStyle;
import com.msp.time.ical.IcalAlarm;
import com.msp.time.ical.IcalCalendar;
import com.msp.time.ical.IcalEvent;
import com.msp.time.intervaltree.IntervalTree;
import com.msp.time.intervaltree.TimeInterval;
import com.msp.time.shiftroster.RosterPlan;
import com.msp.time.shiftroster.ShiftOverride;
import com.msp.time.shiftroster.ShiftType;
import com.msp.time.slatimer.SlaBreachStatus;
import com.msp.time.slatimer.WorkingHoursSchedule;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class CronSchedulingKitTest {

    @Test
    void workingHoursSlaTimerWithHumanDurationInput() {
        ZoneId seoul = ZoneId.of("Asia/Seoul");
        WorkingHoursSchedule schedule = WorkingHoursSchedule.builder()
                .zoneId(seoul)
                .workHours(LocalTime.of(9, 0), LocalTime.of(18, 0))
                .lunchBreak(LocalTime.of(12, 0), LocalTime.of(13, 0))
                .addHoliday(LocalDate.of(2026, 6, 8))
                .build();

        Duration slaTarget = CronSchedulingKit.parseDuration("4h30m");
        ZonedDateTime ticketOpened = ZonedDateTime.of(2026, 6, 5, 16, 0, 0, 0, seoul); // Fri 16:00

        // Fri 16:00-18:00 (2h) + Sat/Sun skip + Mon holiday skip + Tue 09:00-11:30 (2h30m)
        ZonedDateTime deadline = CronSchedulingKit.calculateSlaDeadline(schedule, ticketOpened, slaTarget);
        assertEquals(ZonedDateTime.of(2026, 6, 9, 11, 30, 0, 0, seoul), deadline);

        SlaBreachStatus status = CronSchedulingKit.evaluateSla(
                schedule, ticketOpened, ZonedDateTime.of(2026, 6, 9, 10, 0, 0, 0, seoul), slaTarget);
        assertFalse(status.breached());
        assertEquals("3h", CronSchedulingKit.formatDurationCompact(status.elapsedBusinessTime()));
        assertEquals("1 hour 30 minutes", CronSchedulingKit.formatDurationVerbose(status.remainingBusinessTime()));
    }

    @Test
    void humanDurationParseAndFormatRoundTrip() {
        Duration d = CronSchedulingKit.parseDuration("1d 4h 15s");
        assertEquals("1d4h15s", CronSchedulingKit.formatDurationCompact(d));
        assertEquals("1d 4h 15s", CronSchedulingKit.formatDuration(d, DurationFormatStyle.SPACED_COMPACT));
        assertEquals("1 day 4 hours 15 seconds", CronSchedulingKit.formatDurationVerbose(d));
        assertEquals(Duration.ofMinutes(15), CronSchedulingKit.parseDuration("PT15M"));
    }

    @Test
    void hybridLogicalClockCausalOrderingAndHexCodec() {
        Clock fixedA = Clock.fixed(Instant.ofEpochMilli(1_750_000_000_000L), ZoneOffset.UTC);
        Clock fixedB = Clock.fixed(Instant.ofEpochMilli(1_750_000_002_000L), ZoneOffset.UTC);

        HybridLogicalClock nodeA = CronSchedulingKit.createHlc("api-1", fixedA, 30_000L);
        HybridLogicalClock nodeB = CronSchedulingKit.createHlc("api-2", fixedB, 30_000L);

        HlcTimestamp tA = nodeA.now();
        HlcTimestamp tB = nodeB.now();
        String wireHex = CronSchedulingKit.encodeHlcHex(tB);

        HlcTimestamp received = nodeA.receive(CronSchedulingKit.decodeHlcHex(wireHex));
        assertTrue(received.compareTo(tA) > 0);
        assertTrue(received.compareTo(tB) > 0);
        assertEquals(tB.physicalTimeMs(), received.physicalTimeMs());
        assertEquals(1, received.logicalCounter());
    }

    @Test
    void billingCycleMonthEndClampingAndUpgradeProration() {
        LocalDate anchor = LocalDate.of(2026, 1, 31);
        assertEquals(LocalDate.of(2026, 2, 28), CronSchedulingKit.billingDateForCycle(anchor, 1, BillingInterval.MONTHLY));
        assertEquals(LocalDate.of(2026, 3, 31), CronSchedulingKit.billingDateForCycle(anchor, 2, BillingInterval.MONTHLY));

        BillingPeriod april = CronSchedulingKit.billingPeriod(LocalDate.of(2026, 4, 1), 0, BillingInterval.MONTHLY);
        ProrationResult proration = CronSchedulingKit.calculatePlanChange(
                new BigDecimal("49.00"),
                new BigDecimal("99.00"),
                april,
                LocalDate.of(2026, 4, 16),
                2
        );
        assertEquals(new BigDecimal("24.50"), proration.unusedCredit());
        assertEquals(new BigDecimal("49.50"), proration.newPlanCharge());
        assertEquals(new BigDecimal("25.00"), proration.netAmountDue());
    }

    @Test
    void sloErrorBudgetAndFormattedAllowedDowntime() {
        Duration window = CronSchedulingKit.parseDuration("30d");
        Duration budget = CronSchedulingKit.allowedDowntime(99.9, window);

        assertEquals("43m12s", CronSchedulingKit.formatDurationCompact(budget));
        assertEquals("43 minutes 12 seconds", CronSchedulingKit.formatDurationVerbose(budget));

        ErrorBudgetReport report = CronSchedulingKit.evaluateErrorBudget(99.9, window, Duration.ofMinutes(20));
        assertFalse(report.exhausted());
        assertEquals(Duration.ofSeconds(1392), report.remainingDowntime());
    }

    @Test
    void sloMultiWindowBurnRateAndTimeToExhaustion() {
        Duration window = Duration.ofDays(30);
        double burn = CronSchedulingKit.calculateBurnRate(99.9, 10_000, 144);
        assertEquals(14.4, burn, 1e-6);

        Duration tte = CronSchedulingKit.estimateTimeToExhaustion(window, burn).orElseThrow();
        assertEquals("2d2h", CronSchedulingKit.formatDurationCompact(tte));

        MultiWindowBurnRateAlert alert = CronSchedulingKit.evaluateFastBurn(99.9, window, 0.02, 0.015);
        assertTrue(alert.firing());
        assertEquals(BurnRateSeverity.CRITICAL, alert.severity());
    }

    @Test
    void quartz7FieldCronLastWeekdayAndNthDow() {
        ZoneId utc = ZoneId.of("UTC");
        ZonedDateTime start = ZonedDateTime.of(2026, 6, 1, 0, 0, 0, 0, utc);

        // 3rd Friday of June 2026 = June 19
        ZonedDateTime thirdFri = CronSchedulingKit.nextQuartzExecution("0 0 14 ? * FRI#3 2026", start).orElseThrow();
        assertEquals(ZonedDateTime.of(2026, 6, 19, 14, 0, 0, 0, utc), thirdFri);

        // Last weekday of May 2026 (May 31 is Sunday -> May 29)
        ZonedDateTime lw = CronSchedulingKit.nextQuartzExecution(
                "0 0 17 LW * ?", ZonedDateTime.of(2026, 5, 1, 0, 0, 0, 0, utc)).orElseThrow();
        assertEquals(ZonedDateTime.of(2026, 5, 29, 17, 0, 0, 0, utc), lw);
    }

    @Test
    void awsEventBridgeRateAndCronValidationAndNextN() {
        ZoneId utc = ZoneId.of("UTC");
        ZonedDateTime start = ZonedDateTime.of(2026, 6, 1, 11, 55, 0, 0, utc);

        assertEquals(AwsScheduleType.RATE, CronSchedulingKit.parseAwsSchedule("rate(5 minutes)").type());
        List<ZonedDateTime> rateRuns = CronSchedulingKit.nextAwsExecutions("rate(5 minutes)", start, 2);
        assertEquals(List.of(
                ZonedDateTime.of(2026, 6, 1, 12, 0, 0, 0, utc),
                ZonedDateTime.of(2026, 6, 1, 12, 5, 0, 0, utc)
        ), rateRuns);

        List<ZonedDateTime> cronRuns = CronSchedulingKit.nextAwsExecutions("cron(0 12 * * ? *)", start, 1);
        assertEquals(List.of(ZonedDateTime.of(2026, 6, 1, 12, 0, 0, 0, utc)), cronRuns);

        ValidationResult invalid = CronSchedulingKit.validateAwsSchedule("rate(1 minutes)");
        assertFalse(invalid.valid());
    }

    @Test
    void systemdOnCalendarShorthandAndStepExpressions() {
        ZoneId utc = ZoneId.of("UTC");
        ZonedDateTime ref = ZonedDateTime.of(2026, 6, 5, 9, 0, 0, 0, utc); // Fri

        ZonedDateTime nextWeekday = CronSchedulingKit.nextSystemdExecution("Mon..Fri 09:00:00", ref).orElseThrow();
        assertEquals(ZonedDateTime.of(2026, 6, 8, 9, 0, 0, 0, utc), nextWeekday);

        List<ZonedDateTime> quarterHour = CronSchedulingKit.nextSystemdExecutions("*:0/15", ref, 2);
        assertEquals(List.of(
                ZonedDateTime.of(2026, 6, 5, 9, 15, 0, 0, utc),
                ZonedDateTime.of(2026, 6, 5, 9, 30, 0, 0, utc)
        ), quarterHour);
    }

    @Test
    void multiJobConflictDetectionAcrossQuartzAwsAndSystemdSchedules() {
        ZoneId utc = ZoneId.of("UTC");
        ZonedDateTime start = ZonedDateTime.of(2026, 6, 1, 11, 50, 0, 0, utc);

        // Generate 3 different jobs all converging around 12:00:00 UTC
        List<Instant> quartzTimes = CronSchedulingKit.nextQuartzExecutions("0 0 12 * * ?", start, 1)
                .stream().map(ZonedDateTime::toInstant).toList();
        List<Instant> awsTimes = CronSchedulingKit.nextAwsExecutions("cron(1 12 * * ? *)", start, 1)
                .stream().map(ZonedDateTime::toInstant).toList();
        List<Instant> systemdTimes = CronSchedulingKit.nextSystemdExecutions("*-*-* 12:02:00", start, 1)
                .stream().map(ZonedDateTime::toInstant).toList();

        List<ConflictWindow> conflicts = CronSchedulingKit.findScheduleConflicts(
                Map.of("quartz-billing", quartzTimes, "aws-sync", awsTimes, "systemd-backup", systemdTimes),
                CronSchedulingKit.parseDuration("5m"),
                3
        );
        assertEquals(1, conflicts.size());
        assertEquals(Set.of("quartz-billing", "aws-sync", "systemd-backup"), conflicts.get(0).jobIds());
        assertEquals(3, conflicts.get(0).peakConcurrency());
    }

    @Test
    void dstSafeSpringForwardAndFallBackResolution() {
        ZoneId ny = ZoneId.of("America/New_York");

        // Spring-forward gap: 2026-03-08 02:30 -> shift to 03:00 EDT (-04:00)
        assertEquals(DstEventKind.SPRING_FORWARD_GAP,
                CronSchedulingKit.classifyDst(LocalDateTime.of(2026, 3, 8, 2, 30), ny));
        DstResolution gapRes = CronSchedulingKit.resolveDstSafe(
                LocalDateTime.of(2026, 3, 8, 2, 30), ny,
                GapPolicy.SHIFT_TO_TRANSITION_END, OverlapPolicy.PREFER_EARLIER_OFFSET);
        assertEquals(LocalTime.of(3, 0), gapRes.resolvedExecutions().get(0).toLocalTime());
        assertEquals(ZoneOffset.ofHours(-4), gapRes.resolvedExecutions().get(0).getOffset());

        // Fall-back overlap: 2026-11-01 01:30 -> prefer later offset EST (-05:00)
        DstResolution overlapRes = CronSchedulingKit.resolveDstSafe(
                LocalDateTime.of(2026, 11, 1, 1, 30), ny,
                GapPolicy.SKIP, OverlapPolicy.PREFER_LATER_OFFSET);
        assertEquals(DstEventKind.FALL_BACK_OVERLAP, overlapRes.eventKind());
        assertEquals(ZoneOffset.ofHours(-5), overlapRes.resolvedExecutions().get(0).getOffset());

        // Daily schedule spanning spring-forward with SKIP
        List<ZonedDateTime> daily = CronSchedulingKit.nextDstSafeDailyExecutions(
                ZonedDateTime.of(2026, 3, 7, 1, 0, 0, 0, ny),
                LocalTime.of(2, 30), ny, 2,
                GapPolicy.SKIP, OverlapPolicy.PREFER_EARLIER_OFFSET);
        assertEquals(LocalDate.of(2026, 3, 7), daily.get(0).toLocalDate());
        assertEquals(LocalDate.of(2026, 3, 9), daily.get(1).toLocalDate());
    }

    @Test
    void icalVeventRoundTripAndRRuleExDateRDateExpansion() {
        ZoneId seoul = ZoneId.of("Asia/Seoul");
        IcalEvent event = IcalEvent.builder()
                .uid("weekly-standup@msp.com")
                .dtStart(ZonedDateTime.of(2026, 6, 1, 10, 0, 0, 0, seoul))
                .dtEnd(ZonedDateTime.of(2026, 6, 1, 10, 30, 0, 0, seoul))
                .summary("Weekly Standup")
                .rrule("FREQ=WEEKLY;BYDAY=MO,WE;COUNT=4")
                .addExDate(ZonedDateTime.of(2026, 6, 3, 10, 0, 0, 0, seoul))
                .addRDate(ZonedDateTime.of(2026, 6, 5, 10, 0, 0, 0, seoul))
                .addAlarm(IcalAlarm.display("-PT10M", "Standup soon"))
                .build();

        String ics = CronSchedulingKit.writeIcal(IcalCalendar.ofEvent(event));
        IcalEvent decoded = CronSchedulingKit.parseIcal(ics).events().get(0);
        assertEquals("Weekly Standup", decoded.summary());
        assertEquals(1, decoded.alarms().size());

        List<ZonedDateTime> occurrences = CronSchedulingKit.expandRRule(
                decoded.dtStart(), decoded.rrule(), decoded.rDates(), decoded.exDates(), null, null, 20);
        // Generated Mon Jun 1, Wed Jun 3 (excluded), Mon Jun 8, Wed Jun 10 + RDATE Fri Jun 5
        assertEquals(List.of(
                ZonedDateTime.of(2026, 6, 1, 10, 0, 0, 0, seoul),
                ZonedDateTime.of(2026, 6, 5, 10, 0, 0, 0, seoul),
                ZonedDateTime.of(2026, 6, 8, 10, 0, 0, 0, seoul),
                ZonedDateTime.of(2026, 6, 10, 10, 0, 0, 0, seoul)
        ), occurrences);
    }

    @Test
    void intervalTreeOverlapAndFreeBusySlotFinderEndToEnd() {
        Instant t09 = Instant.parse("2026-06-01T09:00:00Z");
        Instant t10 = Instant.parse("2026-06-01T10:00:00Z");
        Instant t11 = Instant.parse("2026-06-01T11:00:00Z");
        Instant t12 = Instant.parse("2026-06-01T12:00:00Z");

        IntervalTree<String> tree = CronSchedulingKit.createIntervalTree(List.of(
                TimeInterval.of(t09, t10, "alice-standup"),
                TimeInterval.of(Instant.parse("2026-06-01T09:30:00Z"), Instant.parse("2026-06-01T10:30:00Z"), "bob-sync")
        ));
        assertEquals(2, tree.maxConcurrency());
        assertEquals(2, tree.queryPoint(Instant.parse("2026-06-01T09:45:00Z")).size());

        SlotSearchRequest req = SlotSearchRequest.builder()
                .window(t09, t12)
                .meetingDuration(Duration.ofMinutes(45))
                .bufferBefore(Duration.ofMinutes(15))
                .addAttendee(AttendeeCalendar.of("alice", List.of(TimeSlot.of(t09, t10)),
                        WorkingWindow.weekdaysNineToFive(ZoneOffset.UTC)))
                .addAttendee(AttendeeCalendar.of("bob",
                        List.of(TimeSlot.of(Instant.parse("2026-06-01T09:30:00Z"), Instant.parse("2026-06-01T10:30:00Z"))),
                        WorkingWindow.weekdaysNineToFive(ZoneOffset.UTC)))
                .build();

        List<TimeSlot> available = CronSchedulingKit.findAvailableMeetingWindows(req);
        assertEquals(List.of(TimeSlot.of(Instant.parse("2026-06-01T10:45:00Z"), t12)), available);
    }

    @Test
    void shiftRotationAndOnCallRosterFairness() {
        List<ShiftType> pattern = List.of(ShiftType.day(12.0), ShiftType.night(12.0), ShiftType.off(), ShiftType.rest());
        RosterPlan shiftPlan = CronSchedulingKit.generateShiftRoster(
                LocalDate.of(2026, 6, 1),
                LocalDate.of(2026, 6, 4),
                List.of("T1", "T2", "T3", "T4"),
                pattern,
                1,
                List.of(ShiftOverride.pto(LocalDate.of(2026, 6, 1), "T1", "Leave"))
        );
        assertEquals(16, shiftPlan.assignments().size());
        assertTrue(shiftPlan.assignmentsForMember("T1").get(0).overridden());

        RosterPlan onCall = CronSchedulingKit.generateOnCallRotation(
                LocalDate.of(2026, 6, 1),
                LocalDate.of(2026, 6, 6),
                List.of("sre-1", "sre-2"),
                3,
                Map.of("sre-1", Set.of(LocalDate.of(2026, 6, 1))),
                ShiftType.onCall(24.0)
        );
        assertEquals("sre-2", onCall.assignments().get(0).memberId());
        assertEquals(2, onCall.fairnessSummary().get("sre-1").workingShifts());
        assertEquals(4, onCall.fairnessSummary().get("sre-2").workingShifts());
    }

    @Test
    void batch4TimeSkillsThroughFacade() {
        var esc = CronSchedulingKit.escalationTimer(List.of(
                new com.msp.time.escalation.EscalationPolicyTimer.EscalationTier(1, "l1", Duration.ofMinutes(5)),
                new com.msp.time.escalation.EscalationPolicyTimer.EscalationTier(2, "l2", Duration.ofMinutes(10))
        ));
        Instant t0 = Instant.parse("2026-12-15T00:00:00Z");
        assertEquals(2, esc.evaluate(t0, null, t0.plusSeconds(400)).currentLevel());

        assertTrue(CronSchedulingKit.usFederalHolidays().isHoliday(LocalDate.of(2026, 7, 3)));
        assertEquals("병오", CronSchedulingKit.ganjiOfYear(2026).koreanName());
        assertEquals(26, CronSchedulingKit.koreanAge(LocalDate.of(2000, 6, 15), LocalDate.of(2026, 6, 15)).manAge());

        var trial = CronSchedulingKit.trialGraceTracker(Duration.ofDays(14), Duration.ofDays(3));
        assertEquals(com.msp.time.trialgrace.TrialGracePeriodTracker.Phase.GRACE_PERIOD,
                trial.evaluate(t0, t0.plus(Duration.ofDays(15))).phase());
    }

    @Test
    void batch5TimeSkillsThroughFacade() {
        var iv = CronSchedulingKit.parseIsoInterval("2026-12-15T00:00:00Z/PT1H");
        assertEquals(Duration.ofHours(1), iv.duration());

        var det = CronSchedulingKit.detectEpochUnit(1_765_000_000_000L);
        assertEquals(com.msp.time.epochunit.EpochUnitDetector.EpochUnit.MILLISECONDS, det.unit());

        var vc = CronSchedulingKit.emptyVectorClock().increment("n1");
        assertEquals(1L, vc.asMap().get("n1"));

        byte[] sntp = CronSchedulingKit.encodeSntpRequest(Instant.parse("2026-12-15T00:00:00Z"));
        assertEquals(4, CronSchedulingKit.decodeSntpPacket(sntp).version());

        var mc = CronSchedulingKit.fakeMonotonicClock(0L);
        mc.advance(Duration.ofMillis(50));
        assertEquals(Duration.ofMillis(50), mc.elapsedSince(0L));
    }

    @Test
    void batch6TimeSkillsThroughFacade() {
        var bucket = CronSchedulingKit.calendarBucketOf(
                Instant.parse("2026-03-15T12:00:00Z"), ZoneOffset.UTC,
                com.msp.time.calbucket.SlidingCalendarBucket.Granularity.DAILY);
        assertEquals("2026-03-15", bucket.label());

        var ret = CronSchedulingKit.retentionTierPolicy(1, 0, 0, ZoneOffset.UTC)
                .evaluate(List.of(new com.msp.time.retention.RetentionTierPolicy.Snapshot("s1", Instant.parse("2026-01-01T00:00:00Z"))));
        assertEquals(1, ret.keep().size());

        var budget = CronSchedulingKit.splitDeadlineBudget(Duration.ofMillis(500), Duration.ofMillis(100), List.of(
                new com.msp.time.budgetsplit.DeadlineBudgetSplitter.HopSpec("db", 1.0, Duration.ofMillis(10), Duration.ofMillis(500))));
        assertEquals(Duration.ofMillis(400), budget.get("db"));

        var mw = CronSchedulingKit.maintenanceWindowPlanner(
                new com.msp.time.maintwindow.MaintenanceWindowPlanner.WindowSpec(
                        Set.of(java.time.DayOfWeek.SUNDAY), LocalTime.of(2, 0), Duration.ofHours(1), ZoneOffset.UTC), Set.of());
        assertTrue(mw.isInMaintenance(Instant.parse("2026-01-04T02:30:00Z")));

        var mt = CronSchedulingKit.milestoneTracker(
                java.time.Clock.fixed(Instant.parse("2026-01-01T12:00:00Z"), ZoneOffset.UTC), Duration.ofHours(1));
        mt.register("rel", Instant.parse("2026-01-01T00:00:00Z"), Instant.parse("2026-01-02T00:00:00Z"));
        assertEquals(0.5, mt.evaluate("rel").progressRatio(), 1e-9);
    }

    @Test
    void batch7TimeSkillsThroughFacade() {
        assertEquals("2026-W53-4", CronSchedulingKit.isoWeekDate(LocalDate.of(2026, 12, 31)).format());

        var f445 = CronSchedulingKit.fiscal445Calendar(
                2026, LocalDate.of(2026, 2, 1), com.msp.time.fiscal445.FiscalQuarter445Calendar.Pattern.P_4_4_5);
        assertEquals(1, f445.resolve(LocalDate.of(2026, 2, 1)).quarter());

        var krx = CronSchedulingKit.marketSession(
                com.msp.time.market.MarketTradingHoursCalculator.Market.KRX,
                java.time.ZonedDateTime.of(2026, 6, 15, 10, 0, 0, 0, java.time.ZoneId.of("Asia/Seoul")).toInstant(),
                Set.of());
        assertEquals(com.msp.time.market.MarketTradingHoursCalculator.Session.REGULAR, krx);

        assertTrue(CronSchedulingKit.solarTimes(37.5665, 126.9780, LocalDate.of(2026, 6, 21)).dayLength().toHours() >= 14);
        assertNotNull(CronSchedulingKit.moonPhase(LocalDate.of(2026, 6, 21)).phase());
    }

    @Test
    void batch8TimeSkillsThroughFacade() {
        assertEquals(java.util.Optional.of(java.time.ZoneId.of("Asia/Shanghai")),
                CronSchedulingKit.resolveTimezoneAbbreviation("CST", "Asia"));
        assertEquals(2, CronSchedulingKit.auditDstTransitions(java.time.ZoneId.of("America/New_York"), 2026).size());
        assertEquals(LocalDate.of(2026, 11, 19), CronSchedulingKit.parseFuzzyDate("Nov 19th, 2026"));
        assertEquals(LocalDate.of(2026, 12, 31),
                CronSchedulingKit.resolveRelativeDate("end of month", LocalDate.of(2026, 12, 23)));

        var clk = new java.util.concurrent.atomic.AtomicLong(0L);
        var sw = CronSchedulingKit.newLapStopwatch(clk::get);
        clk.addAndGet(1_000L);
        sw.lap("a");
        assertEquals(1_000L, sw.summary().p50Nanos());
    }

    @Test
    void batch9TimeSkillsThroughFacade() {
        Instant t0 = Instant.parse("2026-12-01T00:00:00Z");
        var canary = CronSchedulingKit.newCanaryRolloutScheduler(
                List.of(new com.msp.time.canarysched.CanaryRolloutScheduler.Stage(10, Duration.ofMinutes(5))));
        assertEquals(10, canary.evaluate(t0, t0.plusSeconds(60)).trafficPercent());

        var rel = CronSchedulingKit.calculateMtbfMttr(Duration.ofSeconds(100),
                List.of(new com.msp.time.reliability.MtbfMttrCalculator.Outage(t0, t0.plusSeconds(10))));
        assertEquals(0.90, rel.availabilityRatio(), 1e-9);

        var wm = CronSchedulingKit.newWatermarkTracker(Duration.ofSeconds(5));
        assertFalse(wm.observe(t0).late());

        assertEquals(1, CronSchedulingKit.mergeSessionWindows(List.of(t0, t0.plusSeconds(30)), Duration.ofMinutes(1)).size());
        assertEquals(t0, CronSchedulingKit.assignTumblingWindow(t0.plusSeconds(30), Duration.ofMinutes(5)).start());
    }

    @Test
    void batch10TimeSkillsThroughFacade() {
        Instant t0 = Instant.parse("2026-12-01T00:00:00Z");
        var ramp = CronSchedulingKit.newRateRampUp(0.0, 100.0, Duration.ofMinutes(10),
                com.msp.time.rampup.RateScheduleRampUp.Curve.LINEAR, 1);
        assertEquals(50.0, ramp.rateAt(t0, t0.plus(Duration.ofMinutes(5))), 1e-6);
        assertEquals("*/15 9-12 * * 1-5", CronSchedulingKit.compressCron5("0,15,30,45 9,10,11,12 * * 1,2,3,4,5"));
        assertEquals("1994-**-**", CronSchedulingKit.redactBirthDate(
                LocalDate.of(1994, 7, 15), com.msp.time.datemask.BirthDateMaskRedactor.Policy.MASK_MONTH_DAY, null));
        assertEquals(120, CronSchedulingKit.splitPayrollShift(
                LocalDateTime.of(2026, 12, 1, 9, 0), LocalDateTime.of(2026, 12, 1, 19, 0), 480, false).overtimeMinutes());
        var rq = CronSchedulingKit.newAppointmentReminderQueue();
        rq.schedule("a1", t0.plus(Duration.ofHours(2)), List.of(Duration.ofHours(1)), "PUSH");
        assertEquals(1, rq.pollDue(t0.plus(Duration.ofHours(1))).size());
    }
}

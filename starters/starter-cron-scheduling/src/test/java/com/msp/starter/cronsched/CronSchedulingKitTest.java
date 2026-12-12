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
import com.msp.time.hlc.HlcTimestamp;
import com.msp.time.hlc.HybridLogicalClock;
import com.msp.time.humanduration.DurationFormatStyle;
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
}

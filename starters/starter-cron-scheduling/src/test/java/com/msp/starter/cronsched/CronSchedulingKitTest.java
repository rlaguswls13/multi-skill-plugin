package com.msp.starter.cronsched;

import com.msp.time.billingcycle.BillingInterval;
import com.msp.time.billingcycle.BillingPeriod;
import com.msp.time.billingcycle.ProrationResult;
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
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;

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
}

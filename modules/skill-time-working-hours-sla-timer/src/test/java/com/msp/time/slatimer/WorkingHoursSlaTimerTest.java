package com.msp.time.slatimer;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;

import static org.junit.jupiter.api.Assertions.*;

class WorkingHoursSlaTimerTest {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

    @Test
    void elapsedBusinessDurationExcludesLunchBreak() {
        WorkingHoursSchedule schedule = WorkingHoursSchedule.standardWithLunch(SEOUL);
        WorkingHoursSlaTimer timer = new WorkingHoursSlaTimer(schedule);

        // Monday 2026-06-01 10:00 -> 15:00 = (10:00-12:00: 2h) + (13:00-15:00: 2h) = 4h
        ZonedDateTime start = ZonedDateTime.of(2026, 6, 1, 10, 0, 0, 0, SEOUL);
        ZonedDateTime end = ZonedDateTime.of(2026, 6, 1, 15, 0, 0, 0, SEOUL);

        assertEquals(Duration.ofHours(4), timer.elapsedBusinessDuration(start, end));
        assertEquals(Duration.ofHours(8), schedule.dailyWorkingDuration());
    }

    @Test
    void calculateDeadlineSkipsWeekendAndHoliday() {
        WorkingHoursSchedule schedule = WorkingHoursSchedule.builder()
                .zoneId(SEOUL)
                .workHours(LocalTime.of(9, 0), LocalTime.of(18, 0))
                .lunchBreak(LocalTime.of(12, 0), LocalTime.of(13, 0))
                .addHoliday(LocalDate.of(2026, 6, 8)) // Monday holiday
                .build();
        WorkingHoursSlaTimer timer = new WorkingHoursSlaTimer(schedule);

        // Friday 2026-06-05 16:00 + 4h business time:
        // Fri 16:00-18:00 (2h), Sat/Sun skipped, Mon 2026-06-08 holiday skipped, Tue 2026-06-09 09:00-11:00 (2h)
        ZonedDateTime start = ZonedDateTime.of(2026, 6, 5, 16, 0, 0, 0, SEOUL);
        ZonedDateTime deadline = timer.calculateDeadline(start, Duration.ofHours(4));

        assertEquals(ZonedDateTime.of(2026, 6, 9, 11, 0, 0, 0, SEOUL), deadline);
    }

    @Test
    void ticketCreatedAfterHoursStartsCountingNextBusinessMorning() {
        WorkingHoursSchedule schedule = WorkingHoursSchedule.standardNineToSix(SEOUL);
        WorkingHoursSlaTimer timer = new WorkingHoursSlaTimer(schedule);

        // Saturday 2026-06-06 14:00 + 3h -> Monday 2026-06-08 12:00
        ZonedDateTime saturday = ZonedDateTime.of(2026, 6, 6, 14, 0, 0, 0, SEOUL);
        assertFalse(timer.isWithinWorkingHours(saturday));

        ZonedDateTime deadline = timer.calculateDeadline(saturday, Duration.ofHours(3));
        assertEquals(ZonedDateTime.of(2026, 6, 8, 12, 0, 0, 0, SEOUL), deadline);
        assertTrue(timer.isWithinWorkingHours(ZonedDateTime.of(2026, 6, 8, 9, 0, 0, 0, SEOUL)));
        assertFalse(timer.isWithinWorkingHours(ZonedDateTime.of(2026, 6, 8, 18, 0, 0, 0, SEOUL)));
    }

    @Test
    void evaluateReportsNotBreachedAndBreachedAccurately() {
        WorkingHoursSchedule schedule = WorkingHoursSchedule.standardNineToSix(SEOUL);
        WorkingHoursSlaTimer timer = new WorkingHoursSlaTimer(schedule);

        ZonedDateTime start = ZonedDateTime.of(2026, 6, 1, 9, 0, 0, 0, SEOUL);
        Duration target = Duration.ofHours(4);

        SlaBreachStatus ok = timer.evaluate(start, ZonedDateTime.of(2026, 6, 1, 11, 30, 0, 0, SEOUL), target);
        assertFalse(ok.breached());
        assertEquals(Duration.ofMinutes(150), ok.elapsedBusinessTime());
        assertEquals(Duration.ofMinutes(90), ok.remainingBusinessTime());
        assertEquals(Duration.ZERO, ok.overdueBusinessTime());

        SlaBreachStatus breached = timer.evaluate(start, ZonedDateTime.of(2026, 6, 1, 14, 15, 0, 0, SEOUL), target);
        assertTrue(breached.breached());
        assertEquals(Duration.ofMinutes(315), breached.elapsedBusinessTime());
        assertEquals(Duration.ZERO, breached.remainingBusinessTime());
        assertEquals(Duration.ofMinutes(75), breached.overdueBusinessTime());
    }

    @Test
    void handlesCrossTimezoneInputConsistently() {
        WorkingHoursSchedule schedule = WorkingHoursSchedule.standardNineToSix(SEOUL);
        WorkingHoursSlaTimer timer = new WorkingHoursSlaTimer(schedule);

        // 2026-06-01 01:00 UTC == 10:00 KST, 04:30 UTC == 13:30 KST -> 3h30m
        ZonedDateTime startUtc = ZonedDateTime.of(2026, 6, 1, 1, 0, 0, 0, ZoneId.of("UTC"));
        ZonedDateTime endUtc = ZonedDateTime.of(2026, 6, 1, 4, 30, 0, 0, ZoneId.of("UTC"));

        assertEquals(Duration.ofMinutes(210), timer.elapsedBusinessDuration(startUtc, endUtc));
    }

    @Test
    void rejectsInvalidScheduleAndArguments() {
        assertThrows(IllegalArgumentException.class, () ->
                WorkingHoursSchedule.builder()
                        .workHours(LocalTime.of(18, 0), LocalTime.of(9, 0))
                        .build());

        assertThrows(IllegalArgumentException.class, () ->
                WorkingHoursSchedule.builder()
                        .workHours(LocalTime.of(9, 0), LocalTime.of(18, 0))
                        .lunchBreak(LocalTime.of(18, 30), LocalTime.of(19, 0))
                        .build());

        WorkingHoursSlaTimer timer = new WorkingHoursSlaTimer(WorkingHoursSchedule.standardNineToSix(SEOUL));
        ZonedDateTime t1 = ZonedDateTime.of(2026, 6, 1, 12, 0, 0, 0, SEOUL);
        ZonedDateTime t2 = ZonedDateTime.of(2026, 6, 1, 10, 0, 0, 0, SEOUL);
        assertThrows(IllegalArgumentException.class, () -> timer.elapsedBusinessDuration(t1, t2));
        assertThrows(IllegalArgumentException.class, () -> timer.calculateDeadline(t1, Duration.ofMinutes(-1)));
    }
}

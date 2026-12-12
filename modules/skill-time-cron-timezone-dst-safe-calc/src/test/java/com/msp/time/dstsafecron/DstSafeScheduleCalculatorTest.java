package com.msp.time.dstsafecron;

import org.junit.jupiter.api.Test;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DstSafeScheduleCalculatorTest {

    private static final ZoneId NEW_YORK = ZoneId.of("America/New_York");
    private static final ZoneId LONDON = ZoneId.of("Europe/London");
    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

    @Test
    void newYorkSpringForwardGapPolicies() {
        // 2026-03-08: America/New_York springs forward 02:00 EST -> 03:00 EDT
        LocalDateTime gapTime = LocalDateTime.of(2026, 3, 8, 2, 30);
        assertEquals(DstEventKind.SPRING_FORWARD_GAP, DstSafeScheduleCalculator.classify(gapTime, NEW_YORK));

        DstResolution shiftEnd = DstSafeScheduleCalculator.resolve(
                gapTime, NEW_YORK, GapPolicy.SHIFT_TO_TRANSITION_END, OverlapPolicy.PREFER_EARLIER_OFFSET);
        assertFalse(shiftEnd.skipped());
        assertEquals(1, shiftEnd.resolvedExecutions().size());
        assertEquals(LocalTime.of(3, 0), shiftEnd.resolvedExecutions().get(0).toLocalTime());
        assertEquals(ZoneOffset.ofHours(-4), shiftEnd.resolvedExecutions().get(0).getOffset());

        DstResolution shiftDur = DstSafeScheduleCalculator.resolve(
                gapTime, NEW_YORK, GapPolicy.SHIFT_BY_GAP_DURATION, OverlapPolicy.PREFER_EARLIER_OFFSET);
        assertEquals(LocalTime.of(3, 30), shiftDur.resolvedExecutions().get(0).toLocalTime());
        assertEquals(ZoneOffset.ofHours(-4), shiftDur.resolvedExecutions().get(0).getOffset());

        DstResolution skipped = DstSafeScheduleCalculator.resolve(
                gapTime, NEW_YORK, GapPolicy.SKIP, OverlapPolicy.PREFER_EARLIER_OFFSET);
        assertTrue(skipped.skipped());
        assertTrue(skipped.resolvedExecutions().isEmpty());
    }

    @Test
    void newYorkFallBackOverlapPolicies() {
        // 2026-11-01: America/New_York falls back 02:00 EDT (-04:00) -> 01:00 EST (-05:00)
        LocalDateTime overlapTime = LocalDateTime.of(2026, 11, 1, 1, 30);
        assertEquals(DstEventKind.FALL_BACK_OVERLAP, DstSafeScheduleCalculator.classify(overlapTime, NEW_YORK));

        DstResolution earlier = DstSafeScheduleCalculator.resolve(
                overlapTime, NEW_YORK, GapPolicy.SHIFT_TO_TRANSITION_END, OverlapPolicy.PREFER_EARLIER_OFFSET);
        assertEquals(1, earlier.resolvedExecutions().size());
        assertEquals(ZoneOffset.ofHours(-4), earlier.resolvedExecutions().get(0).getOffset());

        DstResolution later = DstSafeScheduleCalculator.resolve(
                overlapTime, NEW_YORK, GapPolicy.SHIFT_TO_TRANSITION_END, OverlapPolicy.PREFER_LATER_OFFSET);
        assertEquals(1, later.resolvedExecutions().size());
        assertEquals(ZoneOffset.ofHours(-5), later.resolvedExecutions().get(0).getOffset());

        DstResolution both = DstSafeScheduleCalculator.resolve(
                overlapTime, NEW_YORK, GapPolicy.SHIFT_TO_TRANSITION_END, OverlapPolicy.FIRE_BOTH);
        assertEquals(2, both.resolvedExecutions().size());
        assertEquals(ZoneOffset.ofHours(-4), both.resolvedExecutions().get(0).getOffset());
        assertEquals(ZoneOffset.ofHours(-5), both.resolvedExecutions().get(1).getOffset());
        assertEquals(Duration.ofHours(1),
                Duration.between(both.resolvedExecutions().get(0), both.resolvedExecutions().get(1)));
    }

    @Test
    void londonSpringForwardAndFallBack() {
        // 2026-03-29: Europe/London springs forward 01:00 GMT -> 02:00 BST
        LocalDateTime londonGap = LocalDateTime.of(2026, 3, 29, 1, 30);
        DstResolution gapRes = DstSafeScheduleCalculator.resolve(
                londonGap, LONDON, GapPolicy.SHIFT_TO_TRANSITION_END, OverlapPolicy.PREFER_EARLIER_OFFSET);
        assertEquals(DstEventKind.SPRING_FORWARD_GAP, gapRes.eventKind());
        assertEquals(LocalTime.of(2, 0), gapRes.resolvedExecutions().get(0).toLocalTime());
        assertEquals(ZoneOffset.ofHours(1), gapRes.resolvedExecutions().get(0).getOffset());

        // 2026-10-25: Europe/London falls back 02:00 BST -> 01:00 GMT
        LocalDateTime londonOverlap = LocalDateTime.of(2026, 10, 25, 1, 30);
        DstResolution overlapRes = DstSafeScheduleCalculator.resolve(
                londonOverlap, LONDON, GapPolicy.SKIP, OverlapPolicy.PREFER_LATER_OFFSET);
        assertEquals(DstEventKind.FALL_BACK_OVERLAP, overlapRes.eventKind());
        assertEquals(ZoneOffset.UTC, overlapRes.resolvedExecutions().get(0).getOffset());
    }

    @Test
    void nextDailyExecutionsAcrossSpringForwardSkipVsShift() {
        ZonedDateTime start = ZonedDateTime.of(2026, 3, 7, 1, 0, 0, 0, NEW_YORK);

        List<ZonedDateTime> shifted = DstSafeScheduleCalculator.nextDailyExecutions(
                start, LocalTime.of(2, 30), NEW_YORK, 3,
                GapPolicy.SHIFT_TO_TRANSITION_END, OverlapPolicy.PREFER_EARLIER_OFFSET);
        assertEquals(3, shifted.size());
        assertEquals(LocalDateTime.of(2026, 3, 7, 2, 30), shifted.get(0).toLocalDateTime());
        assertEquals(LocalDateTime.of(2026, 3, 8, 3, 0), shifted.get(1).toLocalDateTime()); // shifted!
        assertEquals(LocalDateTime.of(2026, 3, 9, 2, 30), shifted.get(2).toLocalDateTime());

        List<ZonedDateTime> skipped = DstSafeScheduleCalculator.nextDailyExecutions(
                start, LocalTime.of(2, 30), NEW_YORK, 3,
                GapPolicy.SKIP, OverlapPolicy.PREFER_EARLIER_OFFSET);
        assertEquals(3, skipped.size());
        assertEquals(LocalDateTime.of(2026, 3, 7, 2, 30), skipped.get(0).toLocalDateTime());
        assertEquals(LocalDateTime.of(2026, 3, 9, 2, 30), skipped.get(1).toLocalDateTime()); // Mar 8 skipped!
        assertEquals(LocalDateTime.of(2026, 3, 10, 2, 30), skipped.get(2).toLocalDateTime());
    }

    @Test
    void nextDailyExecutionsAcrossFallBackFireBothVsLaterOffset() {
        ZonedDateTime start = ZonedDateTime.of(2026, 11, 1, 0, 30, 0, 0, NEW_YORK);

        List<ZonedDateTime> fireBoth = DstSafeScheduleCalculator.nextDailyExecutions(
                start, LocalTime.of(1, 30), NEW_YORK, 3,
                GapPolicy.SHIFT_TO_TRANSITION_END, OverlapPolicy.FIRE_BOTH);
        assertEquals(3, fireBoth.size());
        assertEquals(ZoneOffset.ofHours(-4), fireBoth.get(0).getOffset()); // Nov 1 01:30 EDT
        assertEquals(ZoneOffset.ofHours(-5), fireBoth.get(1).getOffset()); // Nov 1 01:30 EST
        assertEquals(LocalDateTime.of(2026, 11, 2, 1, 30), fireBoth.get(2).toLocalDateTime());

        List<ZonedDateTime> laterOnly = DstSafeScheduleCalculator.nextDailyExecutions(
                start, LocalTime.of(1, 30), NEW_YORK, 2,
                GapPolicy.SHIFT_TO_TRANSITION_END, OverlapPolicy.PREFER_LATER_OFFSET);
        assertEquals(ZoneOffset.ofHours(-5), laterOnly.get(0).getOffset()); // Nov 1 01:30 EST
        assertEquals(LocalDateTime.of(2026, 11, 2, 1, 30), laterOnly.get(1).toLocalDateTime());
    }

    @Test
    void nonDstZoneWeeklyExecutionsAndInvalidArgs() {
        LocalDateTime seoulNormal = LocalDateTime.of(2026, 3, 8, 2, 30);
        assertEquals(DstEventKind.NORMAL, DstSafeScheduleCalculator.classify(seoulNormal, SEOUL));

        // Weekly Sunday 02:30 in New York spanning 2026-03-08 spring-forward
        ZonedDateTime start = ZonedDateTime.of(2026, 3, 1, 0, 0, 0, 0, NEW_YORK);
        List<ZonedDateTime> sundays = DstSafeScheduleCalculator.nextWeeklyExecutions(
                start, DayOfWeek.SUNDAY, LocalTime.of(2, 30), NEW_YORK, 2,
                GapPolicy.SHIFT_TO_TRANSITION_END, OverlapPolicy.PREFER_EARLIER_OFFSET);
        assertEquals(LocalDateTime.of(2026, 3, 1, 2, 30), sundays.get(0).toLocalDateTime());
        assertEquals(LocalDateTime.of(2026, 3, 8, 3, 0), sundays.get(1).toLocalDateTime());

        assertThrows(IllegalArgumentException.class, () -> DstSafeScheduleCalculator.nextDailyExecutions(
                start, LocalTime.NOON, NEW_YORK, -1, GapPolicy.SKIP, OverlapPolicy.PREFER_EARLIER_OFFSET));
    }
}

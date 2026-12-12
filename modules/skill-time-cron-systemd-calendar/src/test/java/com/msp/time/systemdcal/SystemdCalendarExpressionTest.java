package com.msp.time.systemdcal;

import org.junit.jupiter.api.Test;

import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class SystemdCalendarExpressionTest {

    private static final ZoneId UTC = ZoneId.of("UTC");

    @Test
    void shorthandsDailyWeeklyMonthlyQuarterlyYearly() {
        ZonedDateTime ref = ZonedDateTime.of(2026, 6, 3, 14, 20, 0, 0, UTC); // Wed

        assertEquals(
                ZonedDateTime.of(2026, 6, 4, 0, 0, 0, 0, UTC),
                SystemdCalendarExpression.parse("daily").nextExecution(ref).orElseThrow()
        );
        // Next Monday after Wed June 3 is June 8
        assertEquals(
                ZonedDateTime.of(2026, 6, 8, 0, 0, 0, 0, UTC),
                SystemdCalendarExpression.parse("weekly").nextExecution(ref).orElseThrow()
        );
        assertEquals(
                ZonedDateTime.of(2026, 7, 1, 0, 0, 0, 0, UTC),
                SystemdCalendarExpression.parse("monthly").nextExecution(ref).orElseThrow()
        );
        assertEquals(
                ZonedDateTime.of(2026, 7, 1, 0, 0, 0, 0, UTC),
                SystemdCalendarExpression.parse("quarterly").nextExecution(ref).orElseThrow()
        );
        assertEquals(
                ZonedDateTime.of(2027, 1, 1, 0, 0, 0, 0, UTC),
                SystemdCalendarExpression.parse("yearly").nextExecution(ref).orElseThrow()
        );
    }

    @Test
    void weekdayRangesListsAndWrapAround() {
        SystemdCalendarExpression weekdays = SystemdCalendarExpression.parse("Mon..Fri 09:00:00");
        // Fri 2026-06-05 09:00:00 -> next is Mon 2026-06-08 09:00:00
        ZonedDateTime fri = ZonedDateTime.of(2026, 6, 5, 9, 0, 0, 0, UTC);
        assertEquals(ZonedDateTime.of(2026, 6, 8, 9, 0, 0, 0, UTC), weekdays.nextExecution(fri).orElseThrow());

        // Wrap-around Fri..Mon 08:00 (Fri, Sat, Sun, Mon)
        SystemdCalendarExpression longWeekend = SystemdCalendarExpression.parse("Fri..Mon 08:00");
        ZonedDateTime thu = ZonedDateTime.of(2026, 6, 4, 12, 0, 0, 0, UTC);
        List<ZonedDateTime> next4 = longWeekend.nextExecutions(thu, 4);
        assertEquals(List.of(
                ZonedDateTime.of(2026, 6, 5, 8, 0, 0, 0, UTC),
                ZonedDateTime.of(2026, 6, 6, 8, 0, 0, 0, UTC),
                ZonedDateTime.of(2026, 6, 7, 8, 0, 0, 0, UTC),
                ZonedDateTime.of(2026, 6, 8, 8, 0, 0, 0, UTC)
        ), next4);
    }

    @Test
    void dateAndTimeWildcardsAndSteps() {
        SystemdCalendarExpression firstOfMonth = SystemdCalendarExpression.parse("*-*-01 00:00:00");
        ZonedDateTime midMonth = ZonedDateTime.of(2026, 6, 15, 10, 0, 0, 0, UTC);
        assertEquals(ZonedDateTime.of(2026, 7, 1, 0, 0, 0, 0, UTC), firstOfMonth.nextExecution(midMonth).orElseThrow());

        // *:0/15 -> every 15 minutes at :00, :15, :30, :45 (seconds = 00)
        SystemdCalendarExpression every15Min = SystemdCalendarExpression.parse("*:0/15");
        ZonedDateTime t = ZonedDateTime.of(2026, 6, 1, 10, 14, 30, 0, UTC);
        List<ZonedDateTime> next3 = every15Min.nextExecutions(t, 3);
        assertEquals(List.of(
                ZonedDateTime.of(2026, 6, 1, 10, 15, 0, 0, UTC),
                ZonedDateTime.of(2026, 6, 1, 10, 30, 0, 0, UTC),
                ZonedDateTime.of(2026, 6, 1, 10, 45, 0, 0, UTC)
        ), next3);
    }

    @Test
    void matchesAndExplicitTimezoneSuffix() {
        SystemdCalendarExpression expr = SystemdCalendarExpression.parse("Mon..Fri 09:00:00 Asia/Seoul");
        assertEquals(Optional.of(ZoneId.of("Asia/Seoul")), expr.explicitZone());

        ZonedDateTime utcRef = ZonedDateTime.of(2026, 6, 1, 0, 0, 0, 0, UTC); // 09:00 KST Mon
        assertTrue(expr.matches(utcRef));

        ZonedDateTime next = expr.nextExecution(utcRef).orElseThrow();
        assertEquals(ZonedDateTime.of(2026, 6, 2, 9, 0, 0, 0, ZoneId.of("Asia/Seoul")), next);
    }

    @Test
    void dateRangeWithStepAndYearExhaustion() {
        SystemdCalendarExpression quarterly15th = SystemdCalendarExpression.parse("2026-01..12/3-15 12:00:00");
        ZonedDateTime start = ZonedDateTime.of(2026, 1, 1, 0, 0, 0, 0, UTC);
        List<ZonedDateTime> all = quarterly15th.nextExecutions(start, 10);
        assertEquals(List.of(
                ZonedDateTime.of(2026, 1, 15, 12, 0, 0, 0, UTC),
                ZonedDateTime.of(2026, 4, 15, 12, 0, 0, 0, UTC),
                ZonedDateTime.of(2026, 7, 15, 12, 0, 0, 0, UTC),
                ZonedDateTime.of(2026, 10, 15, 12, 0, 0, 0, UTC)
        ), all);
    }

    @Test
    void invalidExpressionsRejected() {
        assertFalse(SystemdCalendarExpression.isValid(null));
        assertFalse(SystemdCalendarExpression.isValid("  "));
        assertFalse(SystemdCalendarExpression.isValid("Funday 09:00:00"));
        assertFalse(SystemdCalendarExpression.isValid("*-*-* 25:00:00"));
        assertFalse(SystemdCalendarExpression.isValid("*-13-01 00:00:00"));
        assertFalse(SystemdCalendarExpression.isValid("*:0/0"));
        assertThrows(IllegalArgumentException.class, () -> SystemdCalendarExpression.parse("2026-01 00:00"));
    }
}

package com.msp.time.quartzcron;

import org.junit.jupiter.api.Test;

import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class QuartzCronExpressionTest {

    private static final ZoneId UTC = ZoneId.of("UTC");

    @Test
    void standard6And7FieldParsingAndNextExecution() {
        QuartzCronExpression cron = QuartzCronExpression.parse("0 15 10 ? * MON-FRI");
        // 2026-06-05 is Friday
        ZonedDateTime after = ZonedDateTime.of(2026, 6, 5, 10, 15, 0, 0, UTC);
        // Next weekday at 10:15:00 is Monday 2026-06-08
        ZonedDateTime next = cron.nextExecution(after).orElseThrow();
        assertEquals(ZonedDateTime.of(2026, 6, 8, 10, 15, 0, 0, UTC), next);
        assertTrue(cron.matches(next));

        QuartzCronExpression withYear = QuartzCronExpression.parse("30 0/15 9 * * ? 2026");
        ZonedDateTime from = ZonedDateTime.of(2026, 6, 1, 9, 0, 0, 0, UTC);
        assertEquals(ZonedDateTime.of(2026, 6, 1, 9, 0, 30, 0, UTC), withYear.nextExecution(from).orElseThrow());
    }

    @Test
    void lastDayOfMonthAndLastWeekdaySpecials() {
        // L: last day of month (Feb 2024 leap = 29, Feb 2026 non-leap = 28)
        QuartzCronExpression lastDay = QuartzCronExpression.parse("0 0 23 L * ?");
        assertEquals(
                ZonedDateTime.of(2024, 2, 29, 23, 0, 0, 0, UTC),
                lastDay.nextExecution(ZonedDateTime.of(2024, 2, 1, 0, 0, 0, 0, UTC)).orElseThrow()
        );
        assertEquals(
                ZonedDateTime.of(2026, 2, 28, 23, 0, 0, 0, UTC),
                lastDay.nextExecution(ZonedDateTime.of(2026, 2, 1, 0, 0, 0, 0, UTC)).orElseThrow()
        );

        // L-3: 3 days before last day of April (30 - 3 = 27)
        QuartzCronExpression lMinus3 = QuartzCronExpression.parse("0 0 12 L-3 * ?");
        assertEquals(
                ZonedDateTime.of(2026, 4, 27, 12, 0, 0, 0, UTC),
                lMinus3.nextExecution(ZonedDateTime.of(2026, 4, 1, 0, 0, 0, 0, UTC)).orElseThrow()
        );

        // LW: last weekday of May 2026 (May 31 is Sunday -> Friday May 29)
        QuartzCronExpression lw = QuartzCronExpression.parse("0 0 17 LW * ?");
        assertEquals(
                ZonedDateTime.of(2026, 5, 29, 17, 0, 0, 0, UTC),
                lw.nextExecution(ZonedDateTime.of(2026, 5, 1, 0, 0, 0, 0, UTC)).orElseThrow()
        );
    }

    @Test
    void nearestWeekdayWRespectsMonthBoundaries() {
        // 2026-08-01 is Saturday -> 1W must jump forward to Monday 2026-08-03 (never into July)
        QuartzCronExpression firstW = QuartzCronExpression.parse("0 0 9 1W * ?");
        assertEquals(
                ZonedDateTime.of(2026, 8, 3, 9, 0, 0, 0, UTC),
                firstW.nextExecution(ZonedDateTime.of(2026, 8, 1, 0, 0, 0, 0, UTC)).orElseThrow()
        );

        // 2026-05-31 is Sunday -> 31W must move back to Friday 2026-05-29 (never into June)
        QuartzCronExpression thirtyFirstW = QuartzCronExpression.parse("0 0 9 31W * ?");
        assertEquals(
                ZonedDateTime.of(2026, 5, 29, 9, 0, 0, 0, UTC),
                thirtyFirstW.nextExecution(ZonedDateTime.of(2026, 5, 1, 0, 0, 0, 0, UTC)).orElseThrow()
        );
    }

    @Test
    void nthWeekdayHashAndLastDowL() {
        // 3rd Friday of June 2026: June 5 (1st), June 12 (2nd), June 19 (3rd)
        QuartzCronExpression thirdFri = QuartzCronExpression.parse("0 0 14 ? * FRI#3");
        assertEquals(
                ZonedDateTime.of(2026, 6, 19, 14, 0, 0, 0, UTC),
                thirdFri.nextExecution(ZonedDateTime.of(2026, 6, 1, 0, 0, 0, 0, UTC)).orElseThrow()
        );

        // Last Friday of June 2026: June 26 (6L == FRIL)
        QuartzCronExpression lastFri = QuartzCronExpression.parse("0 30 16 ? * 6L");
        assertEquals(
                ZonedDateTime.of(2026, 6, 26, 16, 30, 0, 0, UTC),
                lastFri.nextExecution(ZonedDateTime.of(2026, 6, 1, 0, 0, 0, 0, UTC)).orElseThrow()
        );
    }

    @Test
    void yearExhaustionAndNextNExecutions() {
        QuartzCronExpression pastYear = QuartzCronExpression.parse("0 0 0 1 JAN ? 2025");
        assertEquals(Optional.empty(), pastYear.nextExecution(ZonedDateTime.of(2026, 1, 1, 0, 0, 0, 0, UTC)));

        QuartzCronExpression every10Min = QuartzCronExpression.parse("0 0/10 * * * ?");
        List<ZonedDateTime> next3 = every10Min.nextExecutions(ZonedDateTime.of(2026, 6, 1, 12, 5, 0, 0, UTC), 3);
        assertEquals(List.of(
                ZonedDateTime.of(2026, 6, 1, 12, 10, 0, 0, UTC),
                ZonedDateTime.of(2026, 6, 1, 12, 20, 0, 0, UTC),
                ZonedDateTime.of(2026, 6, 1, 12, 30, 0, 0, UTC)
        ), next3);
    }

    @Test
    void invalidExpressionsAreRejected() {
        assertFalse(QuartzCronExpression.isValid(null));
        assertFalse(QuartzCronExpression.isValid("   "));
        assertFalse(QuartzCronExpression.isValid("0 0 12 * *")); // only 5 fields
        assertFalse(QuartzCronExpression.isValid("0 0 12 ? * ?")); // both ?
        assertFalse(QuartzCronExpression.isValid("0 0 12 * * *")); // neither ?
        assertFalse(QuartzCronExpression.isValid("60 0 12 * * ?")); // sec out of range
        assertFalse(QuartzCronExpression.isValid("0 0 12 ? * FRI#6")); // #6 invalid
        assertThrows(IllegalArgumentException.class, () -> QuartzCronExpression.parse("0 0 25 * * ?"));
    }
}

package com.msp.time.rrule;

import org.junit.jupiter.api.Test;

import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class RRuleExpanderTest {

    @Test
    void weeklyByDayWithIntervalAndCount() {
        // Mon 2026-06-01 09:00 UTC, every 2 weeks on MO, WE, FR, count=5
        ZonedDateTime start = ZonedDateTime.of(2026, 6, 1, 9, 0, 0, 0, ZoneOffset.UTC);
        List<ZonedDateTime> occ = RRuleExpander.expand(
                start,
                "FREQ=WEEKLY;INTERVAL=2;BYDAY=MO,WE,FR;COUNT=5",
                List.of(),
                List.of(),
                null,
                null,
                100
        );
        assertEquals(List.of(
                ZonedDateTime.of(2026, 6, 1, 9, 0, 0, 0, ZoneOffset.UTC),  // Mon
                ZonedDateTime.of(2026, 6, 3, 9, 0, 0, 0, ZoneOffset.UTC),  // Wed
                ZonedDateTime.of(2026, 6, 5, 9, 0, 0, 0, ZoneOffset.UTC),  // Fri
                ZonedDateTime.of(2026, 6, 15, 9, 0, 0, 0, ZoneOffset.UTC), // Mon (+2w)
                ZonedDateTime.of(2026, 6, 17, 9, 0, 0, 0, ZoneOffset.UTC)  // Wed (+2w)
        ), occ);
    }

    @Test
    void monthlyLastFridayAndNegativeMonthDay() {
        ZonedDateTime start = ZonedDateTime.of(2026, 1, 1, 10, 0, 0, 0, ZoneOffset.UTC);
        // Last Friday of each month for 3 months: Jan 30, Feb 27, Mar 27
        List<ZonedDateTime> lastFridays = RRuleExpander.expand(
                start, "FREQ=MONTHLY;BYDAY=-1FR;COUNT=3", List.of(), List.of(), null, null, 100);
        assertEquals(List.of(
                ZonedDateTime.of(2026, 1, 30, 10, 0, 0, 0, ZoneOffset.UTC),
                ZonedDateTime.of(2026, 2, 27, 10, 0, 0, 0, ZoneOffset.UTC),
                ZonedDateTime.of(2026, 3, 27, 10, 0, 0, 0, ZoneOffset.UTC)
        ), lastFridays);

        // Last day of each month (BYMONTHDAY=-1): Jan 31, Feb 28, Mar 31
        List<ZonedDateTime> monthEnds = RRuleExpander.expand(
                start, "FREQ=MONTHLY;BYMONTHDAY=-1;COUNT=3", List.of(), List.of(), null, null, 100);
        assertEquals(List.of(
                ZonedDateTime.of(2026, 1, 31, 10, 0, 0, 0, ZoneOffset.UTC),
                ZonedDateTime.of(2026, 2, 28, 10, 0, 0, 0, ZoneOffset.UTC),
                ZonedDateTime.of(2026, 3, 31, 10, 0, 0, 0, ZoneOffset.UTC)
        ), monthEnds);
    }

    @Test
    void combinesRDateExDateDeduplicatesAndSorts() {
        ZoneId seoul = ZoneId.of("Asia/Seoul");
        ZonedDateTime start = ZonedDateTime.of(2026, 6, 1, 10, 0, 0, 0, seoul);
        // Daily for 4 days: Jun 1, 2, 3, 4
        // Exclude Jun 2 (specified in UTC instant to test timezone-agnostic Instant exclusion)
        ZonedDateTime exDateUtc = ZonedDateTime.of(2026, 6, 2, 1, 0, 0, 0, ZoneOffset.UTC);
        // Add RDATE: Jun 3 (duplicate) + Jun 10 (extra)
        List<ZonedDateTime> rDates = List.of(
                ZonedDateTime.of(2026, 6, 3, 10, 0, 0, 0, seoul),
                ZonedDateTime.of(2026, 6, 10, 10, 0, 0, 0, seoul)
        );

        List<ZonedDateTime> result = RRuleExpander.expand(
                start, "FREQ=DAILY;COUNT=4", rDates, List.of(exDateUtc), null, null, 100);

        assertEquals(List.of(
                ZonedDateTime.of(2026, 6, 1, 10, 0, 0, 0, seoul),
                ZonedDateTime.of(2026, 6, 3, 10, 0, 0, 0, seoul),
                ZonedDateTime.of(2026, 6, 4, 10, 0, 0, 0, seoul),
                ZonedDateTime.of(2026, 6, 10, 10, 0, 0, 0, seoul)
        ), result);
    }

    @Test
    void yearlyWithUntilAndRangeFilter() {
        ZonedDateTime start = ZonedDateTime.of(2025, 3, 15, 12, 0, 0, 0, ZoneOffset.UTC);
        List<ZonedDateTime> occ = RRuleExpander.expand(
                start,
                "FREQ=YEARLY;BYMONTH=3;BYMONTHDAY=15;UNTIL=20280315T120000Z",
                List.of(),
                List.of(),
                ZonedDateTime.of(2026, 1, 1, 0, 0, 0, 0, ZoneOffset.UTC),
                ZonedDateTime.of(2028, 12, 31, 23, 59, 59, 0, ZoneOffset.UTC),
                100
        );
        assertEquals(List.of(
                ZonedDateTime.of(2026, 3, 15, 12, 0, 0, 0, ZoneOffset.UTC),
                ZonedDateTime.of(2027, 3, 15, 12, 0, 0, 0, ZoneOffset.UTC),
                ZonedDateTime.of(2028, 3, 15, 12, 0, 0, 0, ZoneOffset.UTC)
        ), occ);
    }

    @Test
    void rejectsInvalidRRuleExpressions() {
        assertThrows(IllegalArgumentException.class, () -> RRule.parse("INTERVAL=2"));
        assertThrows(IllegalArgumentException.class, () -> RRule.parse("FREQ=DAILY;COUNT=5;UNTIL=20260610T000000Z"));
        assertThrows(IllegalArgumentException.class, () -> RRule.parse("FREQ=DAILY;INTERVAL=0"));
        assertThrows(IllegalArgumentException.class, () -> RRule.parse("FREQ=MONTHLY;BYMONTHDAY=0"));
    }
}

package com.msp.time.isoweek;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class Iso8601WorkweekCalculatorTest {

    @Test
    void roundTripsIsoWeekDateAndHandles53WeekYears() {
        LocalDate date = LocalDate.of(2026, 12, 31);
        var iso = Iso8601WorkweekCalculator.fromLocalDate(date);
        assertEquals("2026-W53-4", iso.format());
        assertEquals(date, Iso8601WorkweekCalculator.parseIsoWeekDate("2026-W53-4"));
        assertEquals(53, Iso8601WorkweekCalculator.weeksInYear(2026));
        assertEquals(52, Iso8601WorkweekCalculator.weeksInYear(2025));
    }

    @Test
    void computesWeekAndQuarterBoundaries() {
        var wr = Iso8601WorkweekCalculator.weekRange(2026, 1);
        assertEquals(LocalDate.of(2025, 12, 29), wr.startInclusive());
        assertEquals(LocalDate.of(2026, 1, 4), wr.endInclusive());

        var qr = Iso8601WorkweekCalculator.quarterRange(2026, 2);
        assertEquals(LocalDate.of(2026, 4, 1), qr.startInclusive());
        assertEquals(LocalDate.of(2026, 6, 30), qr.endInclusive());
        assertEquals(2, Iso8601WorkweekCalculator.quarterOf(LocalDate.of(2026, 5, 15)));
    }

    @Test
    void rejectsInvalidWeek53In52WeekYear() {
        assertThrows(IllegalArgumentException.class,
                () -> Iso8601WorkweekCalculator.parseIsoWeekDate("2025-W53-1"));
        assertThrows(IllegalArgumentException.class,
                () -> Iso8601WorkweekCalculator.quarterRange(2026, 5));
    }
}

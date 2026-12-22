package com.msp.time.fiscal445;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class FiscalQuarter445CalendarTest {

    @Test
    void resolves445PeriodsAndQuartersAccurately() {
        var cal = new FiscalQuarter445Calendar(2026, LocalDate.of(2026, 2, 1), FiscalQuarter445Calendar.Pattern.P_4_4_5);
        // Week 1 -> Q1 P1 W1
        var d1 = cal.resolve(LocalDate.of(2026, 2, 1));
        assertEquals(new FiscalQuarter445Calendar.FiscalDate(2026, 1, 1, 1, 1), d1);

        // Week 9 (56 days later) -> Q1 P3 W1 (after 4+4=8 weeks)
        var d2 = cal.resolve(LocalDate.of(2026, 2, 1).plusWeeks(8));
        assertEquals(1, d2.quarter());
        assertEquals(3, d2.period());
        assertEquals(1, d2.weekInPeriod());

        // Week 14 (13 weeks later) -> Q2 P4 W1
        var d3 = cal.resolve(LocalDate.of(2026, 2, 1).plusWeeks(13));
        assertEquals(2, d3.quarter());
        assertEquals(4, d3.period());
    }

    @Test
    void computesPeriodStartDateFor454Pattern() {
        var cal = new FiscalQuarter445Calendar(2026, LocalDate.of(2026, 1, 4), FiscalQuarter445Calendar.Pattern.P_4_5_4);
        assertEquals(LocalDate.of(2026, 1, 4).plusWeeks(9), cal.periodStart(2026, 3));
    }

    @Test
    void rejectsDateBeforeBaseStartOrInvalidPeriod() {
        var cal = new FiscalQuarter445Calendar(2026, LocalDate.of(2026, 2, 1), FiscalQuarter445Calendar.Pattern.P_4_4_5);
        assertThrows(IllegalArgumentException.class, () -> cal.resolve(LocalDate.of(2026, 1, 31)));
        assertThrows(IllegalArgumentException.class, () -> cal.periodStart(2026, 13));
    }
}

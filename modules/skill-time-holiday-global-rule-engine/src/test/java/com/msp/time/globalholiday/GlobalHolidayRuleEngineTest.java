package com.msp.time.globalholiday;

import org.junit.jupiter.api.Test;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.Month;

import static org.junit.jupiter.api.Assertions.*;

class GlobalHolidayRuleEngineTest {

    @Test
    void computesUsFederalHolidaysAndWeekendObservedShifts() {
        var us = GlobalHolidayRuleEngine.usFederalPreset();
        // 2026-07-04 is Saturday -> observed on Friday 2026-07-03
        assertTrue(us.isHoliday(LocalDate.of(2026, 7, 3)));
        assertFalse(us.isHoliday(LocalDate.of(2026, 7, 4)));
        // Thanksgiving 2026 = 4th Thursday of November = 2026-11-26
        assertTrue(us.isHoliday(LocalDate.of(2026, 11, 26)));
    }

    @Test
    void computesNextMondaySubstituteHolidayPolicy() {
        var kr = new GlobalHolidayRuleEngine()
                .addFixed("어린이날", Month.MAY, 5, GlobalHolidayRuleEngine.ObservedPolicy.NEXT_MONDAY);
        // 2024-05-05 is Sunday -> Monday 2024-05-06
        var h = kr.holidaysForYear(2024).get(0);
        assertEquals(LocalDate.of(2024, 5, 6), h.date());
        assertTrue(h.observed());
    }

    @Test
    void computesLastWeekdayOfMonth() {
        var engine = new GlobalHolidayRuleEngine()
                .addLastWeekday("Memorial Day", Month.MAY, DayOfWeek.MONDAY);
        assertEquals(LocalDate.of(2026, 5, 25), engine.holidaysForYear(2026).get(0).date());
    }

    @Test
    void keepsExactDateWhenPolicyIsNone() {
        var engine = new GlobalHolidayRuleEngine()
                .addFixed("FixedDay", Month.JULY, 4, GlobalHolidayRuleEngine.ObservedPolicy.NONE);
        var h = engine.holidaysForYear(2026).get(0);
        assertEquals(LocalDate.of(2026, 7, 4), h.date());
        assertFalse(h.observed());
    }

    @Test
    void sortsHolidaysChronologicallyWithinYear() {
        var us = GlobalHolidayRuleEngine.usFederalPreset();
        var list = us.holidaysForYear(2026);
        assertEquals(7, list.size());
        for (int i = 1; i < list.size(); i++) {
            assertFalse(list.get(i).date().isBefore(list.get(i - 1).date()));
        }
    }
}

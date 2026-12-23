package com.msp.time.overtime;

import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

class PayrollOvertimeSplitterTest {

    @Test
    void splitsRegularOvertimeAndNightShiftMinutes() {
        var b = PayrollOvertimeSplitter.splitShift(
                LocalDateTime.of(2026, 12, 1, 14, 0),
                LocalDateTime.of(2026, 12, 2, 0, 0), 480, false);
        assertEquals(600, b.totalMinutes());
        assertEquals(480, b.regularMinutes());
        assertEquals(120, b.overtimeMinutes());
        assertEquals(120, b.nightMinutes());
        assertEquals(0, b.holidayMinutes());
    }

    @Test
    void calculatesWeightedPayHoursForHolidayShift() {
        var b = PayrollOvertimeSplitter.splitShift(
                LocalDateTime.of(2026, 12, 25, 9, 0),
                LocalDateTime.of(2026, 12, 25, 17, 0), 480, true);
        assertEquals(480, b.holidayMinutes());
        assertEquals(12.0, PayrollOvertimeSplitter.weightedPayHours(b, 1.5, 0.5, 1.5), 1e-6);
    }

    @Test
    void rejectsInvertedShift() {
        var t = LocalDateTime.of(2026, 12, 1, 10, 0);
        assertThrows(IllegalArgumentException.class, () -> PayrollOvertimeSplitter.splitShift(t, t, 480, false));
    }
}

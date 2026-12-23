package com.msp.time.overtime;

import java.time.*;

/**
 * Pure Java 21 work-shift payroll splitter separating regular, overtime (>8h/day), night-shift (22:00-06:00), and holiday minutes.
 */
public final class PayrollOvertimeSplitter {

    public record ShiftBreakdown(long totalMinutes, long regularMinutes, long overtimeMinutes,
                                 long nightMinutes, long holidayMinutes) {}

    private PayrollOvertimeSplitter() {}

    public static ShiftBreakdown splitShift(LocalDateTime start, LocalDateTime end, int regularDailyLimitMinutes, boolean holiday) {
        if (start == null || end == null || !end.isAfter(start) || regularDailyLimitMinutes < 0) {
            throw new IllegalArgumentException("Invalid shift bounds");
        }
        long total = Duration.between(start, end).toMinutes();
        long regular = holiday ? 0 : Math.min(total, regularDailyLimitMinutes);
        long overtime = holiday ? 0 : Math.max(0, total - regularDailyLimitMinutes);
        long holidayMins = holiday ? total : 0;

        long night = 0;
        LocalDateTime cursor = start;
        for (long i = 0; i < total; i++) {
            int hour = cursor.getHour();
            if (hour >= 22 || hour < 6) night++;
            cursor = cursor.plusMinutes(1);
        }
        return new ShiftBreakdown(total, regular, overtime, night, holidayMins);
    }

    public static double weightedPayHours(ShiftBreakdown b, double overtimeMultiplier, double nightBonus, double holidayMultiplier) {
        return b.regularMinutes() / 60.0
                + (b.overtimeMinutes() / 60.0) * overtimeMultiplier
                + (b.holidayMinutes() / 60.0) * holidayMultiplier
                + (b.nightMinutes() / 60.0) * nightBonus;
    }
}

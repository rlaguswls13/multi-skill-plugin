package com.msp.time.shiftroster;

import java.util.Objects;

/**
 * Defines a shift category such as Day (주간), Night (야간), Off (비번), Rest (휴무), PTO, or On-Call.
 */
public record ShiftType(
        String code,
        String label,
        double hours,
        boolean workingShift,
        boolean nightOrOnCall
) {
    public ShiftType {
        Objects.requireNonNull(code, "code must not be null");
        Objects.requireNonNull(label, "label must not be null");
        if (code.isBlank()) {
            throw new IllegalArgumentException("code must not be blank");
        }
        if (hours < 0.0 || Double.isNaN(hours) || Double.isInfinite(hours)) {
            throw new IllegalArgumentException("hours must be a finite number >= 0");
        }
    }

    public static ShiftType day(double hours) {
        return new ShiftType("D", "Day", hours, true, false);
    }

    public static ShiftType night(double hours) {
        return new ShiftType("N", "Night", hours, true, true);
    }

    public static ShiftType off() {
        return new ShiftType("B", "Off", 0.0, false, false);
    }

    public static ShiftType rest() {
        return new ShiftType("O", "Rest", 0.0, false, false);
    }

    public static ShiftType pto() {
        return new ShiftType("PTO", "Paid Time Off", 0.0, false, false);
    }

    public static ShiftType onCall(double hours) {
        return new ShiftType("ONCALL", "On-Call", hours, true, true);
    }
}

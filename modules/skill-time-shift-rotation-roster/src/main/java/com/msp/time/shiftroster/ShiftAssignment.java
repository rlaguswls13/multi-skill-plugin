package com.msp.time.shiftroster;

import java.time.LocalDate;
import java.util.Objects;

/**
 * Single member's scheduled shift assignment for a specific date.
 */
public record ShiftAssignment(
        LocalDate date,
        String memberId,
        ShiftType shift,
        boolean overridden,
        String note
) {
    public ShiftAssignment {
        Objects.requireNonNull(date, "date must not be null");
        Objects.requireNonNull(memberId, "memberId must not be null");
        Objects.requireNonNull(shift, "shift must not be null");
        note = note == null ? "" : note;
    }
}

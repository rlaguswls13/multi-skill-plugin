package com.msp.time.shiftroster;

import java.time.LocalDate;
import java.util.Objects;

/**
 * Explicit date-level override (e.g., PTO, sick leave, or manual shift swap) for a member.
 */
public record ShiftOverride(
        LocalDate date,
        String memberId,
        ShiftType overrideShift,
        String reason
) {
    public ShiftOverride {
        Objects.requireNonNull(date, "date must not be null");
        Objects.requireNonNull(memberId, "memberId must not be null");
        Objects.requireNonNull(overrideShift, "overrideShift must not be null");
        if (memberId.isBlank()) {
            throw new IllegalArgumentException("memberId must not be blank");
        }
        reason = reason == null ? "" : reason;
    }

    public static ShiftOverride pto(LocalDate date, String memberId, String reason) {
        return new ShiftOverride(date, memberId, ShiftType.pto(), reason);
    }
}

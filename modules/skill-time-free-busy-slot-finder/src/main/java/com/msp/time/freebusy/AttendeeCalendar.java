package com.msp.time.freebusy;

import java.util.List;
import java.util.Objects;

/**
 * Represents a single attendee's busy calendar blocks and optional local working hours.
 */
public record AttendeeCalendar(
        String attendeeId,
        List<TimeSlot> busySlots,
        WorkingWindow workingWindow
) {
    public AttendeeCalendar {
        Objects.requireNonNull(attendeeId, "attendeeId must not be null");
        if (attendeeId.isBlank()) {
            throw new IllegalArgumentException("attendeeId must not be blank");
        }
        busySlots = busySlots == null ? List.of() : List.copyOf(busySlots);
    }

    public static AttendeeCalendar of(String attendeeId, List<TimeSlot> busySlots) {
        return new AttendeeCalendar(attendeeId, busySlots, null);
    }

    public static AttendeeCalendar of(String attendeeId, List<TimeSlot> busySlots, WorkingWindow workingWindow) {
        return new AttendeeCalendar(attendeeId, busySlots, workingWindow);
    }
}

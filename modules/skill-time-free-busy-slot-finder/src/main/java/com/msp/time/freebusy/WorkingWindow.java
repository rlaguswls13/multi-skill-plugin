package com.msp.time.freebusy;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Defines an attendee's daily working hours in their local {@link ZoneId}.
 */
public record WorkingWindow(
        ZoneId zoneId,
        Set<DayOfWeek> workingDays,
        LocalTime workStart,
        LocalTime workEnd
) {
    public WorkingWindow {
        Objects.requireNonNull(zoneId, "zoneId must not be null");
        Objects.requireNonNull(workingDays, "workingDays must not be null");
        Objects.requireNonNull(workStart, "workStart must not be null");
        Objects.requireNonNull(workEnd, "workEnd must not be null");
        if (!workEnd.isAfter(workStart)) {
            throw new IllegalArgumentException("workEnd must be strictly after workStart");
        }
        workingDays = workingDays.isEmpty()
                ? Set.of()
                : Collections.unmodifiableSet(EnumSet.copyOf(workingDays));
    }

    public static WorkingWindow weekdaysNineToSix(ZoneId zoneId) {
        return new WorkingWindow(
                zoneId,
                EnumSet.of(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY),
                LocalTime.of(9, 0),
                LocalTime.of(18, 0)
        );
    }

    public static WorkingWindow weekdaysNineToFive(ZoneId zoneId) {
        return new WorkingWindow(
                zoneId,
                EnumSet.of(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY),
                LocalTime.of(9, 0),
                LocalTime.of(17, 0)
        );
    }

    /**
     * Expands this working window into concrete {@link TimeSlot} intervals intersecting {@code [rangeStart, rangeEnd)}.
     */
    public List<TimeSlot> toSlotsWithin(Instant rangeStart, Instant rangeEnd) {
        Objects.requireNonNull(rangeStart, "rangeStart must not be null");
        Objects.requireNonNull(rangeEnd, "rangeEnd must not be null");
        if (!rangeEnd.isAfter(rangeStart) || workingDays.isEmpty()) {
            return List.of();
        }
        LocalDate startDate = rangeStart.atZone(zoneId).toLocalDate().minusDays(1);
        LocalDate endDate = rangeEnd.atZone(zoneId).toLocalDate().plusDays(1);

        List<TimeSlot> slots = new ArrayList<>();
        for (LocalDate d = startDate; !d.isAfter(endDate); d = d.plusDays(1)) {
            if (!workingDays.contains(d.getDayOfWeek())) {
                continue;
            }
            Instant dayStart = ZonedDateTime.of(d, workStart, zoneId).toInstant();
            Instant dayEnd = ZonedDateTime.of(d, workEnd, zoneId).toInstant();
            Instant clampedStart = dayStart.isBefore(rangeStart) ? rangeStart : dayStart;
            Instant clampedEnd = dayEnd.isAfter(rangeEnd) ? rangeEnd : dayEnd;
            if (clampedEnd.isAfter(clampedStart)) {
                slots.add(new TimeSlot(clampedStart, clampedEnd));
            }
        }
        return slots;
    }
}

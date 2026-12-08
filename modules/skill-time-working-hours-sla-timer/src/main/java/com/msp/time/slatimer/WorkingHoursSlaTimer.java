package com.msp.time.slatimer;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Objects;

/**
 * Calculates business-hours elapsed duration, SLA deadlines, and breach status
 * while excluding weekends, holidays, lunch breaks, and non-working hours.
 */
public final class WorkingHoursSlaTimer {

    private static final int MAX_SEARCH_DAYS = 36_500; // 100 years safeguard

    private final WorkingHoursSchedule schedule;

    public WorkingHoursSlaTimer(WorkingHoursSchedule schedule) {
        this.schedule = Objects.requireNonNull(schedule, "schedule must not be null");
    }

    public WorkingHoursSchedule schedule() {
        return schedule;
    }

    /**
     * Returns true if the given instant falls within an active working window.
     * Window start is inclusive, window end is exclusive.
     */
    public boolean isWithinWorkingHours(ZonedDateTime dateTime) {
        Objects.requireNonNull(dateTime, "dateTime must not be null");
        ZoneId zone = schedule.zoneId();
        ZonedDateTime zoned = dateTime.withZoneSameInstant(zone);
        Instant target = zoned.toInstant();
        LocalDate date = zoned.toLocalDate();

        for (WorkingHoursSchedule.TimeWindow window : schedule.workingWindowsFor(date)) {
            Instant winStart = ZonedDateTime.of(date, window.start(), zone).toInstant();
            Instant winEnd = ZonedDateTime.of(date, window.end(), zone).toInstant();
            if (!target.isBefore(winStart) && target.isBefore(winEnd)) {
                return true;
            }
        }
        return false;
    }

    public Duration elapsedBusinessDuration(Instant start, Instant end) {
        Objects.requireNonNull(start, "start must not be null");
        Objects.requireNonNull(end, "end must not be null");
        ZoneId zone = schedule.zoneId();
        return elapsedBusinessDuration(start.atZone(zone), end.atZone(zone));
    }

    /**
     * Computes exact elapsed business duration between {@code start} and {@code end}.
     */
    public Duration elapsedBusinessDuration(ZonedDateTime start, ZonedDateTime end) {
        Objects.requireNonNull(start, "start must not be null");
        Objects.requireNonNull(end, "end must not be null");

        Instant startInstant = start.toInstant();
        Instant endInstant = end.toInstant();
        if (endInstant.isBefore(startInstant)) {
            throw new IllegalArgumentException("end must not be before start");
        }
        if (startInstant.equals(endInstant)) {
            return Duration.ZERO;
        }

        ZoneId zone = schedule.zoneId();
        LocalDate currentDate = start.withZoneSameInstant(zone).toLocalDate();
        LocalDate endDate = end.withZoneSameInstant(zone).toLocalDate();

        Duration elapsed = Duration.ZERO;
        while (!currentDate.isAfter(endDate)) {
            List<WorkingHoursSchedule.TimeWindow> windows = schedule.workingWindowsFor(currentDate);
            for (WorkingHoursSchedule.TimeWindow window : windows) {
                Instant winStart = ZonedDateTime.of(currentDate, window.start(), zone).toInstant();
                Instant winEnd = ZonedDateTime.of(currentDate, window.end(), zone).toInstant();

                Instant overlapStart = startInstant.isAfter(winStart) ? startInstant : winStart;
                Instant overlapEnd = endInstant.isBefore(winEnd) ? endInstant : winEnd;
                if (overlapStart.isBefore(overlapEnd)) {
                    elapsed = elapsed.plus(Duration.between(overlapStart, overlapEnd));
                }
            }
            currentDate = currentDate.plusDays(1);
        }
        return elapsed;
    }

    public ZonedDateTime calculateDeadline(Instant start, Duration slaDuration) {
        Objects.requireNonNull(start, "start must not be null");
        return calculateDeadline(start.atZone(schedule.zoneId()), slaDuration);
    }

    /**
     * Calculates the exact SLA deadline by adding {@code slaDuration} of business hours to {@code start}.
     */
    public ZonedDateTime calculateDeadline(ZonedDateTime start, Duration slaDuration) {
        Objects.requireNonNull(start, "start must not be null");
        Objects.requireNonNull(slaDuration, "slaDuration must not be null");
        if (slaDuration.isNegative()) {
            throw new IllegalArgumentException("slaDuration must not be negative");
        }

        ZoneId zone = schedule.zoneId();
        ZonedDateTime zonedStart = start.withZoneSameInstant(zone);
        if (slaDuration.isZero()) {
            return zonedStart;
        }

        Instant cursor = zonedStart.toInstant();
        LocalDate date = zonedStart.toLocalDate();
        Duration remaining = slaDuration;

        for (int daysChecked = 0; daysChecked < MAX_SEARCH_DAYS; daysChecked++) {
            for (WorkingHoursSchedule.TimeWindow window : schedule.workingWindowsFor(date)) {
                Instant winStart = ZonedDateTime.of(date, window.start(), zone).toInstant();
                Instant winEnd = ZonedDateTime.of(date, window.end(), zone).toInstant();

                if (!cursor.isBefore(winEnd)) {
                    continue;
                }
                Instant effectiveStart = cursor.isAfter(winStart) ? cursor : winStart;
                Duration available = Duration.between(effectiveStart, winEnd);
                if (remaining.compareTo(available) <= 0) {
                    return effectiveStart.plus(remaining).atZone(zone);
                }
                remaining = remaining.minus(available);
                cursor = winEnd;
            }
            date = date.plusDays(1);
        }
        throw new IllegalStateException("Could not find sufficient working hours within " + MAX_SEARCH_DAYS + " days");
    }

    /**
     * Evaluates whether an SLA target has been breached as of {@code now}.
     */
    public SlaBreachStatus evaluate(ZonedDateTime start, ZonedDateTime now, Duration slaTarget) {
        Objects.requireNonNull(start, "start must not be null");
        Objects.requireNonNull(now, "now must not be null");
        Objects.requireNonNull(slaTarget, "slaTarget must not be null");
        if (slaTarget.isNegative()) {
            throw new IllegalArgumentException("slaTarget must not be negative");
        }

        ZonedDateTime deadline = calculateDeadline(start, slaTarget);
        Duration elapsed = elapsedBusinessDuration(start, now);
        boolean breached = elapsed.compareTo(slaTarget) > 0;
        Duration remaining = breached ? Duration.ZERO : slaTarget.minus(elapsed);
        Duration overdue = breached ? elapsed.minus(slaTarget) : Duration.ZERO;
        return new SlaBreachStatus(breached, elapsed, remaining, overdue, deadline);
    }
}

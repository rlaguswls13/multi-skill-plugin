package com.msp.time.maintwindow;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Pure Java Maintenance Window Planner.
 * Evaluates whether a timestamp is inside a recurring weekly maintenance window
 * and finds the next non-blackout maintenance slot.
 */
public final class MaintenanceWindowPlanner {

    public record WindowSpec(Set<DayOfWeek> days, LocalTime startTime, Duration duration, ZoneId zone) {
        public WindowSpec {
            if (days == null || days.isEmpty()) throw new IllegalArgumentException("days required");
            Objects.requireNonNull(startTime, "startTime");
            Objects.requireNonNull(duration, "duration");
            if (duration.isZero() || duration.isNegative()) throw new IllegalArgumentException("duration must be > 0");
            Objects.requireNonNull(zone, "zone");
            days = Set.copyOf(days);
        }
    }

    public record ScheduledWindow(Instant start, Instant end) {
        public boolean contains(Instant instant) {
            return !instant.isBefore(start) && instant.isBefore(end);
        }
    }

    private final WindowSpec spec;
    private final Set<LocalDate> blackoutDates;

    public MaintenanceWindowPlanner(WindowSpec spec, Set<LocalDate> blackoutDates) {
        this.spec = Objects.requireNonNull(spec, "spec");
        this.blackoutDates = blackoutDates == null ? Set.of() : Set.copyOf(blackoutDates);
    }

    public boolean isInMaintenance(Instant now) {
        ZonedDateTime zdt = now.atZone(spec.zone());
        for (int dayOffset = -1; dayOffset <= 0; dayOffset++) {
            LocalDate d = zdt.toLocalDate().plusDays(dayOffset);
            if (!spec.days().contains(d.getDayOfWeek()) || blackoutDates.contains(d)) continue;
            ZonedDateTime start = d.atTime(spec.startTime()).atZone(spec.zone());
            ScheduledWindow w = new ScheduledWindow(start.toInstant(), start.toInstant().plus(spec.duration()));
            if (w.contains(now)) return true;
        }
        return false;
    }

    public Optional<ScheduledWindow> nextWindowAfter(Instant after, int maxSearchDays) {
        if (maxSearchDays <= 0) throw new IllegalArgumentException("maxSearchDays must be > 0");
        LocalDate startDate = after.atZone(spec.zone()).toLocalDate();
        for (int i = 0; i <= maxSearchDays; i++) {
            LocalDate d = startDate.plusDays(i);
            if (!spec.days().contains(d.getDayOfWeek()) || blackoutDates.contains(d)) continue;
            Instant ws = d.atTime(spec.startTime()).atZone(spec.zone()).toInstant();
            if (!ws.isBefore(after)) {
                return Optional.of(new ScheduledWindow(ws, ws.plus(spec.duration())));
            }
        }
        return Optional.empty();
    }

    public List<ScheduledWindow> upcomingWindows(Instant after, int count, int maxSearchDays) {
        List<ScheduledWindow> out = new java.util.ArrayList<>();
        Instant cursor = after;
        for (int i = 0; i < count; i++) {
            Optional<ScheduledWindow> next = nextWindowAfter(cursor, maxSearchDays);
            if (next.isEmpty()) break;
            out.add(next.get());
            cursor = next.get().end();
        }
        return List.copyOf(out);
    }
}

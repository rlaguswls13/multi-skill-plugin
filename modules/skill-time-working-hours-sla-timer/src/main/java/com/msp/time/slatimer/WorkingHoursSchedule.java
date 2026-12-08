package com.msp.time.slatimer;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Immutable business-hours schedule configuration supporting working days,
 * daily working hours, optional lunch break, holidays, and timezone.
 */
public final class WorkingHoursSchedule {

    public record TimeWindow(LocalTime start, LocalTime end) {
        public TimeWindow {
            Objects.requireNonNull(start, "start must not be null");
            Objects.requireNonNull(end, "end must not be null");
            if (!start.isBefore(end)) {
                throw new IllegalArgumentException("Window start must be before end: " + start + " .. " + end);
            }
        }

        public Duration duration() {
            return Duration.between(start, end);
        }
    }

    private final ZoneId zoneId;
    private final Set<DayOfWeek> workingDays;
    private final LocalTime workStart;
    private final LocalTime workEnd;
    private final LocalTime breakStart;
    private final LocalTime breakEnd;
    private final Set<LocalDate> holidays;
    private final List<TimeWindow> dailyWindows;

    private WorkingHoursSchedule(Builder builder) {
        this.zoneId = Objects.requireNonNull(builder.zoneId, "zoneId must not be null");
        if (builder.workingDays == null || builder.workingDays.isEmpty()) {
            throw new IllegalArgumentException("At least one working day must be configured");
        }
        this.workingDays = Collections.unmodifiableSet(EnumSet.copyOf(builder.workingDays));
        this.workStart = Objects.requireNonNull(builder.workStart, "workStart must not be null");
        this.workEnd = Objects.requireNonNull(builder.workEnd, "workEnd must not be null");
        if (!workStart.isBefore(workEnd)) {
            throw new IllegalArgumentException("workStart must be before workEnd");
        }
        this.breakStart = builder.breakStart;
        this.breakEnd = builder.breakEnd;
        if ((breakStart == null) != (breakEnd == null)) {
            throw new IllegalArgumentException("Both breakStart and breakEnd must be set together");
        }
        if (breakStart != null) {
            if (!breakStart.isBefore(breakEnd)) {
                throw new IllegalArgumentException("breakStart must be before breakEnd");
            }
            if (breakStart.isBefore(workStart) || breakEnd.isAfter(workEnd)) {
                throw new IllegalArgumentException("Break window must fall within working hours");
            }
            if (breakStart.equals(workStart) && breakEnd.equals(workEnd)) {
                throw new IllegalArgumentException("Break window cannot consume entire working day");
            }
        }
        this.holidays = builder.holidays == null
                ? Set.of()
                : Collections.unmodifiableSet(new HashSet<>(builder.holidays));

        if (breakStart == null) {
            this.dailyWindows = List.of(new TimeWindow(workStart, workEnd));
        } else if (breakStart.equals(workStart)) {
            this.dailyWindows = List.of(new TimeWindow(breakEnd, workEnd));
        } else if (breakEnd.equals(workEnd)) {
            this.dailyWindows = List.of(new TimeWindow(workStart, breakStart));
        } else {
            this.dailyWindows = List.of(
                    new TimeWindow(workStart, breakStart),
                    new TimeWindow(breakEnd, workEnd)
            );
        }
    }

    public static WorkingHoursSchedule standardNineToSix(ZoneId zoneId) {
        return builder()
                .zoneId(zoneId)
                .workHours(LocalTime.of(9, 0), LocalTime.of(18, 0))
                .build();
    }

    public static WorkingHoursSchedule standardWithLunch(ZoneId zoneId) {
        return builder()
                .zoneId(zoneId)
                .workHours(LocalTime.of(9, 0), LocalTime.of(18, 0))
                .lunchBreak(LocalTime.of(12, 0), LocalTime.of(13, 0))
                .build();
    }

    public static Builder builder() {
        return new Builder();
    }

    public ZoneId zoneId() {
        return zoneId;
    }

    public Set<DayOfWeek> workingDays() {
        return workingDays;
    }

    public LocalTime workStart() {
        return workStart;
    }

    public LocalTime workEnd() {
        return workEnd;
    }

    public LocalTime breakStart() {
        return breakStart;
    }

    public LocalTime breakEnd() {
        return breakEnd;
    }

    public Set<LocalDate> holidays() {
        return holidays;
    }

    public boolean isWorkingDay(LocalDate date) {
        Objects.requireNonNull(date, "date must not be null");
        return workingDays.contains(date.getDayOfWeek()) && !holidays.contains(date);
    }

    public List<TimeWindow> workingWindowsFor(LocalDate date) {
        return isWorkingDay(date) ? dailyWindows : List.of();
    }

    public Duration dailyWorkingDuration() {
        Duration total = Duration.ZERO;
        for (TimeWindow w : dailyWindows) {
            total = total.plus(w.duration());
        }
        return total;
    }

    public static final class Builder {
        private ZoneId zoneId = ZoneId.of("UTC");
        private Set<DayOfWeek> workingDays = EnumSet.of(
                DayOfWeek.MONDAY,
                DayOfWeek.TUESDAY,
                DayOfWeek.WEDNESDAY,
                DayOfWeek.THURSDAY,
                DayOfWeek.FRIDAY
        );
        private LocalTime workStart = LocalTime.of(9, 0);
        private LocalTime workEnd = LocalTime.of(18, 0);
        private LocalTime breakStart;
        private LocalTime breakEnd;
        private final Set<LocalDate> holidays = new HashSet<>();

        public Builder zoneId(ZoneId zoneId) {
            this.zoneId = zoneId;
            return this;
        }

        public Builder workingDays(Collection<DayOfWeek> days) {
            Objects.requireNonNull(days, "days must not be null");
            this.workingDays = days.isEmpty() ? EnumSet.noneOf(DayOfWeek.class) : EnumSet.copyOf(days);
            return this;
        }

        public Builder workHours(LocalTime start, LocalTime end) {
            this.workStart = start;
            this.workEnd = end;
            return this;
        }

        public Builder lunchBreak(LocalTime start, LocalTime end) {
            this.breakStart = start;
            this.breakEnd = end;
            return this;
        }

        public Builder clearBreak() {
            this.breakStart = null;
            this.breakEnd = null;
            return this;
        }

        public Builder addHoliday(LocalDate holiday) {
            this.holidays.add(Objects.requireNonNull(holiday, "holiday must not be null"));
            return this;
        }

        public Builder holidays(Collection<LocalDate> holidays) {
            Objects.requireNonNull(holidays, "holidays must not be null");
            this.holidays.clear();
            this.holidays.addAll(holidays);
            return this;
        }

        public WorkingHoursSchedule build() {
            return new WorkingHoursSchedule(this);
        }
    }
}

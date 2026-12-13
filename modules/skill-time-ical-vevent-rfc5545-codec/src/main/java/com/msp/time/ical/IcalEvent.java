package com.msp.time.ical;

import java.time.Instant;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Immutable representation of an RFC 5545 {@code VEVENT} component.
 */
public final class IcalEvent {

    private final String uid;
    private final String summary;
    private final String description;
    private final String location;
    private final ZonedDateTime dtStart;
    private final ZonedDateTime dtEnd;
    private final Instant dtStamp;
    private final boolean allDay;
    private final String rrule;
    private final List<ZonedDateTime> exDates;
    private final List<ZonedDateTime> rDates;
    private final String status;
    private final String organizer;
    private final List<String> attendees;
    private final List<IcalAlarm> alarms;
    private final Map<String, String> extraProperties;

    private IcalEvent(Builder builder) {
        this.uid = Objects.requireNonNull(builder.uid, "uid must not be null");
        if (this.uid.isBlank()) {
            throw new IllegalArgumentException("uid must not be blank");
        }
        this.dtStart = Objects.requireNonNull(builder.dtStart, "dtStart must not be null");
        this.dtEnd = builder.dtEnd;
        if (this.dtEnd != null && this.dtEnd.toInstant().isBefore(this.dtStart.toInstant())) {
            throw new IllegalArgumentException("dtEnd must not be before dtStart");
        }
        this.summary = builder.summary;
        this.description = builder.description;
        this.location = builder.location;
        this.dtStamp = builder.dtStamp;
        this.allDay = builder.allDay;
        this.rrule = builder.rrule;
        this.exDates = List.copyOf(builder.exDates);
        this.rDates = List.copyOf(builder.rDates);
        this.status = builder.status;
        this.organizer = builder.organizer;
        this.attendees = List.copyOf(builder.attendees);
        this.alarms = List.copyOf(builder.alarms);
        this.extraProperties = Collections.unmodifiableMap(new LinkedHashMap<>(builder.extraProperties));
    }

    public static Builder builder() {
        return new Builder();
    }

    public String uid() {
        return uid;
    }

    public String summary() {
        return summary;
    }

    public String description() {
        return description;
    }

    public String location() {
        return location;
    }

    public ZonedDateTime dtStart() {
        return dtStart;
    }

    public ZonedDateTime dtEnd() {
        return dtEnd;
    }

    public Instant dtStamp() {
        return dtStamp;
    }

    public boolean allDay() {
        return allDay;
    }

    public String rrule() {
        return rrule;
    }

    public List<ZonedDateTime> exDates() {
        return exDates;
    }

    public List<ZonedDateTime> rDates() {
        return rDates;
    }

    public String status() {
        return status;
    }

    public String organizer() {
        return organizer;
    }

    public List<String> attendees() {
        return attendees;
    }

    public List<IcalAlarm> alarms() {
        return alarms;
    }

    public Map<String, String> extraProperties() {
        return extraProperties;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof IcalEvent that)) return false;
        return allDay == that.allDay
                && Objects.equals(uid, that.uid)
                && Objects.equals(summary, that.summary)
                && Objects.equals(description, that.description)
                && Objects.equals(location, that.location)
                && Objects.equals(dtStart, that.dtStart)
                && Objects.equals(dtEnd, that.dtEnd)
                && Objects.equals(dtStamp, that.dtStamp)
                && Objects.equals(rrule, that.rrule)
                && Objects.equals(exDates, that.exDates)
                && Objects.equals(rDates, that.rDates)
                && Objects.equals(status, that.status)
                && Objects.equals(organizer, that.organizer)
                && Objects.equals(attendees, that.attendees)
                && Objects.equals(alarms, that.alarms)
                && Objects.equals(extraProperties, that.extraProperties);
    }

    @Override
    public int hashCode() {
        return Objects.hash(uid, summary, description, location, dtStart, dtEnd, dtStamp, allDay,
                rrule, exDates, rDates, status, organizer, attendees, alarms, extraProperties);
    }

    public static final class Builder {
        private String uid;
        private String summary;
        private String description;
        private String location;
        private ZonedDateTime dtStart;
        private ZonedDateTime dtEnd;
        private Instant dtStamp;
        private boolean allDay;
        private String rrule;
        private final List<ZonedDateTime> exDates = new ArrayList<>();
        private final List<ZonedDateTime> rDates = new ArrayList<>();
        private String status;
        private String organizer;
        private final List<String> attendees = new ArrayList<>();
        private final List<IcalAlarm> alarms = new ArrayList<>();
        private final Map<String, String> extraProperties = new LinkedHashMap<>();

        public Builder uid(String uid) {
            this.uid = uid;
            return this;
        }

        public Builder summary(String summary) {
            this.summary = summary;
            return this;
        }

        public Builder description(String description) {
            this.description = description;
            return this;
        }

        public Builder location(String location) {
            this.location = location;
            return this;
        }

        public Builder dtStart(ZonedDateTime dtStart) {
            this.dtStart = dtStart;
            return this;
        }

        public Builder dtEnd(ZonedDateTime dtEnd) {
            this.dtEnd = dtEnd;
            return this;
        }

        public Builder dtStamp(Instant dtStamp) {
            this.dtStamp = dtStamp;
            return this;
        }

        public Builder allDay(boolean allDay) {
            this.allDay = allDay;
            return this;
        }

        public Builder rrule(String rrule) {
            this.rrule = rrule;
            return this;
        }

        public Builder addExDate(ZonedDateTime exDate) {
            this.exDates.add(Objects.requireNonNull(exDate, "exDate must not be null"));
            return this;
        }

        public Builder exDates(List<ZonedDateTime> exDates) {
            this.exDates.clear();
            if (exDates != null) {
                this.exDates.addAll(exDates);
            }
            return this;
        }

        public Builder addRDate(ZonedDateTime rDate) {
            this.rDates.add(Objects.requireNonNull(rDate, "rDate must not be null"));
            return this;
        }

        public Builder rDates(List<ZonedDateTime> rDates) {
            this.rDates.clear();
            if (rDates != null) {
                this.rDates.addAll(rDates);
            }
            return this;
        }

        public Builder status(String status) {
            this.status = status;
            return this;
        }

        public Builder organizer(String organizer) {
            this.organizer = organizer;
            return this;
        }

        public Builder addAttendee(String attendee) {
            this.attendees.add(Objects.requireNonNull(attendee, "attendee must not be null"));
            return this;
        }

        public Builder addAlarm(IcalAlarm alarm) {
            this.alarms.add(Objects.requireNonNull(alarm, "alarm must not be null"));
            return this;
        }

        public Builder putExtraProperty(String key, String value) {
            Objects.requireNonNull(key, "key must not be null");
            Objects.requireNonNull(value, "value must not be null");
            this.extraProperties.put(key, value);
            return this;
        }

        public IcalEvent build() {
            return new IcalEvent(this);
        }
    }
}

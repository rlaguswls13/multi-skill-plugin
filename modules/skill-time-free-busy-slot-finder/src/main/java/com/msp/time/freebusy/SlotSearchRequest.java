package com.msp.time.freebusy;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Immutable search parameters for finding mutually available meeting slots across attendees.
 */
public final class SlotSearchRequest {

    private final Instant windowStart;
    private final Instant windowEnd;
    private final Duration meetingDuration;
    private final Duration bufferBefore;
    private final Duration bufferAfter;
    private final Duration slotStep;
    private final List<AttendeeCalendar> attendees;

    private SlotSearchRequest(Builder builder) {
        this.windowStart = Objects.requireNonNull(builder.windowStart, "windowStart must not be null");
        this.windowEnd = Objects.requireNonNull(builder.windowEnd, "windowEnd must not be null");
        if (!this.windowEnd.isAfter(this.windowStart)) {
            throw new IllegalArgumentException("windowEnd must be strictly after windowStart");
        }
        this.meetingDuration = Objects.requireNonNull(builder.meetingDuration, "meetingDuration must not be null");
        if (this.meetingDuration.isZero() || this.meetingDuration.isNegative()) {
            throw new IllegalArgumentException("meetingDuration must be strictly positive");
        }
        this.bufferBefore = builder.bufferBefore == null ? Duration.ZERO : builder.bufferBefore;
        this.bufferAfter = builder.bufferAfter == null ? Duration.ZERO : builder.bufferAfter;
        if (this.bufferBefore.isNegative() || this.bufferAfter.isNegative()) {
            throw new IllegalArgumentException("buffer durations must not be negative");
        }
        this.slotStep = builder.slotStep;
        if (this.slotStep != null && (this.slotStep.isZero() || this.slotStep.isNegative())) {
            throw new IllegalArgumentException("slotStep must be strictly positive when specified");
        }
        this.attendees = List.copyOf(builder.attendees);
    }

    public static Builder builder() {
        return new Builder();
    }

    public Instant windowStart() {
        return windowStart;
    }

    public Instant windowEnd() {
        return windowEnd;
    }

    public Duration meetingDuration() {
        return meetingDuration;
    }

    public Duration bufferBefore() {
        return bufferBefore;
    }

    public Duration bufferAfter() {
        return bufferAfter;
    }

    public Duration slotStep() {
        return slotStep;
    }

    public List<AttendeeCalendar> attendees() {
        return attendees;
    }

    public static final class Builder {
        private Instant windowStart;
        private Instant windowEnd;
        private Duration meetingDuration;
        private Duration bufferBefore = Duration.ZERO;
        private Duration bufferAfter = Duration.ZERO;
        private Duration slotStep;
        private final List<AttendeeCalendar> attendees = new ArrayList<>();

        public Builder window(Instant start, Instant end) {
            this.windowStart = start;
            this.windowEnd = end;
            return this;
        }

        public Builder meetingDuration(Duration meetingDuration) {
            this.meetingDuration = meetingDuration;
            return this;
        }

        public Builder bufferBefore(Duration bufferBefore) {
            this.bufferBefore = bufferBefore;
            return this;
        }

        public Builder bufferAfter(Duration bufferAfter) {
            this.bufferAfter = bufferAfter;
            return this;
        }

        public Builder buffer(Duration symmetricBuffer) {
            this.bufferBefore = symmetricBuffer;
            this.bufferAfter = symmetricBuffer;
            return this;
        }

        public Builder slotStep(Duration slotStep) {
            this.slotStep = slotStep;
            return this;
        }

        public Builder addAttendee(AttendeeCalendar attendee) {
            this.attendees.add(Objects.requireNonNull(attendee, "attendee must not be null"));
            return this;
        }

        public Builder attendees(List<AttendeeCalendar> attendees) {
            this.attendees.clear();
            if (attendees != null) {
                this.attendees.addAll(attendees);
            }
            return this;
        }

        public SlotSearchRequest build() {
            return new SlotSearchRequest(this);
        }
    }
}

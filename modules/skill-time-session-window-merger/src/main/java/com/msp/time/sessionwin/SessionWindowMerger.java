package com.msp.time.sessionwin;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * Groups sorted or unsorted event timestamps into contiguous session windows separated
 * by a configurable inactivity gap.
 */
public final class SessionWindowMerger {

    public record SessionWindow(Instant start, Instant end, int eventCount) {
        public Duration duration() {
            return Duration.between(start, end);
        }
    }

    private SessionWindowMerger() {
    }

    public static List<SessionWindow> merge(List<Instant> eventTimestamps, Duration inactivityGap) {
        Objects.requireNonNull(eventTimestamps, "eventTimestamps must not be null");
        Objects.requireNonNull(inactivityGap, "inactivityGap must not be null");
        if (inactivityGap.isNegative()) {
            throw new IllegalArgumentException("inactivityGap must be >= 0");
        }
        if (eventTimestamps.isEmpty()) {
            return List.of();
        }
        List<Instant> sorted = eventTimestamps.stream()
                .sorted(Comparator.naturalOrder())
                .toList();

        List<SessionWindow> sessions = new ArrayList<>();
        Instant start = sorted.get(0);
        Instant end = start;
        int count = 1;

        for (int i = 1; i < sorted.size(); i++) {
            Instant ts = sorted.get(i);
            if (Duration.between(end, ts).compareTo(inactivityGap) <= 0) {
                end = ts;
                count++;
            } else {
                sessions.add(new SessionWindow(start, end, count));
                start = ts;
                end = ts;
                count = 1;
            }
        }
        sessions.add(new SessionWindow(start, end, count));
        return List.copyOf(sessions);
    }
}

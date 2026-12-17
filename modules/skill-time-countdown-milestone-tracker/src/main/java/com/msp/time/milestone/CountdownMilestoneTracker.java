package com.msp.time.milestone;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Pure Java Countdown &amp; Milestone Tracker.
 * Computes remaining/overdue duration, progress percentage, and milestone status (UPCOMING, DUE_SOON, OVERDUE, COMPLETED).
 */
public final class CountdownMilestoneTracker {

    public enum Status { UPCOMING, DUE_SOON, OVERDUE, COMPLETED }

    public record Milestone(String id, Instant startAt, Instant dueAt, boolean completed) {}

    public record MilestoneReport(
            String id,
            Status status,
            Duration remaining,
            double progressRatio
    ) {}

    private final Clock clock;
    private final Duration dueSoonThreshold;
    private final Map<String, Milestone> milestones = new LinkedHashMap<>();

    public CountdownMilestoneTracker(Clock clock, Duration dueSoonThreshold) {
        this.clock = Objects.requireNonNull(clock, "clock");
        this.dueSoonThreshold = Objects.requireNonNull(dueSoonThreshold, "dueSoonThreshold");
    }

    public void register(String id, Instant startAt, Instant dueAt) {
        if (id == null || id.isBlank()) throw new IllegalArgumentException("id blank");
        Objects.requireNonNull(startAt, "startAt");
        Objects.requireNonNull(dueAt, "dueAt");
        if (!dueAt.isAfter(startAt)) throw new IllegalArgumentException("dueAt must be after startAt");
        milestones.put(id, new Milestone(id, startAt, dueAt, false));
    }

    public void markCompleted(String id) {
        Milestone m = milestones.get(id);
        if (m == null) throw new IllegalArgumentException("Unknown milestone: " + id);
        milestones.put(id, new Milestone(m.id(), m.startAt(), m.dueAt(), true));
    }

    public MilestoneReport evaluate(String id) {
        Milestone m = milestones.get(id);
        if (m == null) throw new IllegalArgumentException("Unknown milestone: " + id);
        Instant now = clock.instant();
        Duration remaining = Duration.between(now, m.dueAt());
        long totalMs = Math.max(1L, Duration.between(m.startAt(), m.dueAt()).toMillis());
        long elapsedMs = Duration.between(m.startAt(), now).toMillis();
        double ratio = Math.max(0.0, Math.min(1.0, (double) elapsedMs / totalMs));

        Status status;
        if (m.completed()) {
            status = Status.COMPLETED;
        } else if (remaining.isNegative() || remaining.isZero()) {
            status = Status.OVERDUE;
        } else if (remaining.compareTo(dueSoonThreshold) <= 0) {
            status = Status.DUE_SOON;
        } else {
            status = Status.UPCOMING;
        }
        return new MilestoneReport(m.id(), status, remaining, ratio);
    }

    public List<MilestoneReport> evaluateAllSortedByDue() {
        return milestones.values().stream()
                .sorted(Comparator.comparing(Milestone::dueAt))
                .map(m -> evaluate(m.id()))
                .toList();
    }
}

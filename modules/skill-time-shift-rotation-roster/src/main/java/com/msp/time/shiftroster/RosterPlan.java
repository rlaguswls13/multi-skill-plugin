package com.msp.time.shiftroster;

import java.time.LocalDate;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Complete shift roster or on-call schedule along with per-member fairness statistics.
 */
public record RosterPlan(
        LocalDate startDate,
        LocalDate endDate,
        List<ShiftAssignment> assignments,
        Map<String, MemberFairnessStats> fairnessSummary
) {
    public RosterPlan {
        Objects.requireNonNull(startDate, "startDate must not be null");
        Objects.requireNonNull(endDate, "endDate must not be null");
        assignments = List.copyOf(Objects.requireNonNull(assignments, "assignments must not be null"));
        fairnessSummary = Collections.unmodifiableMap(new LinkedHashMap<>(
                Objects.requireNonNull(fairnessSummary, "fairnessSummary must not be null")));
    }

    public List<ShiftAssignment> assignmentsForDate(LocalDate date) {
        Objects.requireNonNull(date, "date must not be null");
        return assignments.stream().filter(a -> a.date().equals(date)).toList();
    }

    public List<ShiftAssignment> assignmentsForMember(String memberId) {
        Objects.requireNonNull(memberId, "memberId must not be null");
        return assignments.stream().filter(a -> a.memberId().equals(memberId)).toList();
    }

    /**
     * Returns the difference between the maximum and minimum {@code totalHours} across all members.
     */
    public double maxHoursGap() {
        if (fairnessSummary.isEmpty()) {
            return 0.0;
        }
        double min = Double.POSITIVE_INFINITY;
        double max = Double.NEGATIVE_INFINITY;
        for (MemberFairnessStats stats : fairnessSummary.values()) {
            if (stats.totalHours() < min) min = stats.totalHours();
            if (stats.totalHours() > max) max = stats.totalHours();
        }
        return max - min;
    }
}

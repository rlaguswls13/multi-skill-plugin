package com.msp.time.shiftroster;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Generates deterministic shift rotation rosters (e.g., 4-team Day/Night/Off/Rest patterns)
 * and fairness-balanced On-Call rotation schedules with PTO exclusions and manual overrides.
 */
public final class ShiftRotationScheduler {

    private ShiftRotationScheduler() {
    }

    /**
     * Generates a cyclic shift roster across {@code [startDate, endDate]} (inclusive).
     * Member {@code i} on day offset {@code d} receives {@code cyclePattern[(d + i * staggerOffset) % cycleLen]}
     * unless overridden by {@code overrides}.
     */
    public static RosterPlan generateShiftRoster(
            LocalDate startDate,
            LocalDate endDate,
            List<String> members,
            List<ShiftType> cyclePattern,
            int staggerOffset,
            List<ShiftOverride> overrides
    ) {
        validateDateRangeAndMembers(startDate, endDate, members);
        Objects.requireNonNull(cyclePattern, "cyclePattern must not be null");
        if (cyclePattern.isEmpty()) {
            throw new IllegalArgumentException("cyclePattern must not be empty");
        }
        if (staggerOffset < 0) {
            throw new IllegalArgumentException("staggerOffset must be >= 0");
        }

        Map<OverrideKey, ShiftOverride> overrideMap = new HashMap<>();
        if (overrides != null) {
            for (ShiftOverride ov : overrides) {
                if (ov != null) {
                    overrideMap.put(new OverrideKey(ov.date(), ov.memberId()), ov);
                }
            }
        }

        int cycleLen = cyclePattern.size();
        long totalDays = ChronoUnit.DAYS.between(startDate, endDate) + 1;
        List<ShiftAssignment> assignments = new ArrayList<>((int) (totalDays * members.size()));

        for (long d = 0; d < totalDays; d++) {
            LocalDate date = startDate.plusDays(d);
            for (int mIdx = 0; mIdx < members.size(); mIdx++) {
                String member = members.get(mIdx);
                ShiftOverride ov = overrideMap.get(new OverrideKey(date, member));
                if (ov != null) {
                    assignments.add(new ShiftAssignment(date, member, ov.overrideShift(), true, ov.reason()));
                } else {
                    int patternIdx = (int) ((d + (long) mIdx * staggerOffset) % cycleLen);
                    ShiftType shift = cyclePattern.get(patternIdx);
                    assignments.add(new ShiftAssignment(date, member, shift, false, ""));
                }
            }
        }

        return new RosterPlan(startDate, endDate, assignments, computeFairness(members, assignments));
    }

    /**
     * Generates a primary On-Call rotation across {@code [startDate, endDate]} (inclusive),
     * rotating every {@code rotationDays}. When the nominal assignee is on PTO, selects the
     * available member with the fewest cumulative on-call assignments (ties broken by member order).
     */
    public static RosterPlan generateOnCallRotation(
            LocalDate startDate,
            LocalDate endDate,
            List<String> members,
            int rotationDays,
            Map<String, Set<LocalDate>> ptoDatesByMember,
            ShiftType onCallShift
    ) {
        validateDateRangeAndMembers(startDate, endDate, members);
        if (rotationDays < 1) {
            throw new IllegalArgumentException("rotationDays must be >= 1");
        }
        Objects.requireNonNull(onCallShift, "onCallShift must not be null");

        Map<String, Set<LocalDate>> ptoMap = ptoDatesByMember == null ? Map.of() : ptoDatesByMember;
        Map<String, Integer> assignedCount = new LinkedHashMap<>();
        for (String m : members) {
            assignedCount.put(m, 0);
        }

        long totalDays = ChronoUnit.DAYS.between(startDate, endDate) + 1;
        List<ShiftAssignment> assignments = new ArrayList<>((int) totalDays);

        for (long d = 0; d < totalDays; d++) {
            LocalDate date = startDate.plusDays(d);
            int nominalIdx = (int) ((d / rotationDays) % members.size());
            String nominal = members.get(nominalIdx);

            if (!isOnPto(ptoMap, nominal, date)) {
                assignments.add(new ShiftAssignment(date, nominal, onCallShift, false, ""));
                assignedCount.put(nominal, assignedCount.get(nominal) + 1);
            } else {
                String fallback = pickFairFallback(members, ptoMap, assignedCount, date);
                if (fallback == null) {
                    throw new IllegalStateException("No available member for on-call on " + date + " (all members on PTO)");
                }
                assignments.add(new ShiftAssignment(
                        date, fallback, onCallShift, true, "Fallback for " + nominal + " (PTO)"));
                assignedCount.put(fallback, assignedCount.get(fallback) + 1);
            }
        }

        return new RosterPlan(startDate, endDate, assignments, computeFairness(members, assignments));
    }

    private static boolean isOnPto(Map<String, Set<LocalDate>> ptoMap, String member, LocalDate date) {
        Set<LocalDate> dates = ptoMap.get(member);
        return dates != null && dates.contains(date);
    }

    private static String pickFairFallback(
            List<String> members,
            Map<String, Set<LocalDate>> ptoMap,
            Map<String, Integer> assignedCount,
            LocalDate date
    ) {
        String best = null;
        int minCount = Integer.MAX_VALUE;
        for (String member : members) {
            if (isOnPto(ptoMap, member, date)) {
                continue;
            }
            int count = assignedCount.get(member);
            if (count < minCount) {
                minCount = count;
                best = member;
            }
        }
        return best;
    }

    private static void validateDateRangeAndMembers(LocalDate startDate, LocalDate endDate, List<String> members) {
        Objects.requireNonNull(startDate, "startDate must not be null");
        Objects.requireNonNull(endDate, "endDate must not be null");
        if (endDate.isBefore(startDate)) {
            throw new IllegalArgumentException("endDate must not be before startDate");
        }
        Objects.requireNonNull(members, "members must not be null");
        if (members.isEmpty()) {
            throw new IllegalArgumentException("members must not be empty");
        }
        Set<String> unique = new LinkedHashSet<>();
        for (String m : members) {
            if (m == null || m.isBlank()) {
                throw new IllegalArgumentException("memberId must not be null or blank");
            }
            if (!unique.add(m)) {
                throw new IllegalArgumentException("Duplicate memberId: " + m);
            }
        }
    }

    private static Map<String, MemberFairnessStats> computeFairness(
            List<String> members,
            List<ShiftAssignment> assignments
    ) {
        Map<String, MutableStats> accum = new LinkedHashMap<>();
        for (String m : members) {
            accum.put(m, new MutableStats());
        }
        for (ShiftAssignment a : assignments) {
            MutableStats s = accum.computeIfAbsent(a.memberId(), k -> new MutableStats());
            ShiftType shift = a.shift();
            if (shift.workingShift()) {
                s.workingShifts++;
            } else {
                s.offShifts++;
            }
            s.totalHours += shift.hours();
            if (shift.nightOrOnCall()) {
                s.nightOrOnCallShifts++;
            }
            s.countsByCode.merge(shift.code(), 1, Integer::sum);
        }

        Map<String, MemberFairnessStats> summary = new LinkedHashMap<>();
        for (Map.Entry<String, MutableStats> entry : accum.entrySet()) {
            MutableStats s = entry.getValue();
            summary.put(entry.getKey(), new MemberFairnessStats(
                    entry.getKey(),
                    s.workingShifts,
                    s.offShifts,
                    s.totalHours,
                    s.nightOrOnCallShifts,
                    s.countsByCode
            ));
        }
        return summary;
    }

    private record OverrideKey(LocalDate date, String memberId) {
    }

    private static final class MutableStats {
        int workingShifts;
        int offShifts;
        double totalHours;
        int nightOrOnCallShifts;
        final Map<String, Integer> countsByCode = new LinkedHashMap<>();
    }
}

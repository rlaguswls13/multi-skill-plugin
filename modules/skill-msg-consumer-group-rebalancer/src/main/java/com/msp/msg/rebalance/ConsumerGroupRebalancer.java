package com.msp.msg.rebalance;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Consumer-group partition rebalancer supporting RANGE, ROUND_ROBIN, and COOPERATIVE_STICKY assignment strategies (Pure Java 21).
 */
public final class ConsumerGroupRebalancer {

    public enum Strategy {
        RANGE, ROUND_ROBIN, COOPERATIVE_STICKY
    }

    private ConsumerGroupRebalancer() {
    }

    public static Map<String, List<Integer>> assign(Strategy strategy, List<String> members, int partitionCount) {
        return assign(strategy, members, partitionCount, Map.of());
    }

    public static Map<String, List<Integer>> assign(Strategy strategy, List<String> members,
                                                    int partitionCount, Map<String, List<Integer>> previousAssignment) {
        Objects.requireNonNull(strategy, "strategy");
        Objects.requireNonNull(members, "members");
        Objects.requireNonNull(previousAssignment, "previousAssignment");
        if (partitionCount < 1) throw new IllegalArgumentException("partitionCount must be >= 1");

        List<String> sortedMembers = new ArrayList<>(new LinkedHashSet<>(members));
        Collections.sort(sortedMembers);
        Map<String, List<Integer>> result = new LinkedHashMap<>();
        for (String m : sortedMembers) result.put(m, new ArrayList<>());
        if (sortedMembers.isEmpty()) return result;

        switch (strategy) {
            case RANGE -> assignRange(sortedMembers, partitionCount, result);
            case ROUND_ROBIN -> assignRoundRobin(sortedMembers, partitionCount, result);
            case COOPERATIVE_STICKY -> assignSticky(sortedMembers, partitionCount, previousAssignment, result);
        }
        Map<String, List<Integer>> frozen = new LinkedHashMap<>();
        for (Map.Entry<String, List<Integer>> e : result.entrySet()) {
            Collections.sort(e.getValue());
            frozen.put(e.getKey(), List.copyOf(e.getValue()));
        }
        return frozen;
    }

    public static int countMovedPartitions(Map<String, List<Integer>> previous, Map<String, List<Integer>> current) {
        Map<Integer, String> prevOwner = invert(previous);
        Map<Integer, String> currOwner = invert(current);
        int moved = 0;
        for (Map.Entry<Integer, String> e : currOwner.entrySet()) {
            String before = prevOwner.get(e.getKey());
            if (before != null && !before.equals(e.getValue())) moved++;
        }
        return moved;
    }

    private static void assignRange(List<String> members, int partitionCount, Map<String, List<Integer>> out) {
        int n = members.size();
        int base = partitionCount / n;
        int rem = partitionCount % n;
        int p = 0;
        for (int i = 0; i < n; i++) {
            int count = base + (i < rem ? 1 : 0);
            List<Integer> list = out.get(members.get(i));
            for (int j = 0; j < count; j++) list.add(p++);
        }
    }

    private static void assignRoundRobin(List<String> members, int partitionCount, Map<String, List<Integer>> out) {
        int n = members.size();
        for (int p = 0; p < partitionCount; p++) {
            out.get(members.get(p % n)).add(p);
        }
    }

    private static void assignSticky(List<String> members, int partitionCount,
                                     Map<String, List<Integer>> prev, Map<String, List<Integer>> out) {
        int n = members.size();
        int minQuota = partitionCount / n;
        int maxQuota = minQuota + (partitionCount % n == 0 ? 0 : 1);
        int extraSlots = partitionCount % n;

        Set<Integer> assigned = new LinkedHashSet<>();
        int membersAtMax = 0;

        // 1. Retain previous assignments up to member quota
        for (String m : members) {
            List<Integer> old = prev.getOrDefault(m, List.of());
            int cap = (extraSlots == 0 || membersAtMax >= extraSlots) ? minQuota : maxQuota;
            for (int p : old) {
                if (p >= 0 && p < partitionCount && !assigned.contains(p) && out.get(m).size() < cap) {
                    out.get(m).add(p);
                    assigned.add(p);
                }
            }
            if (extraSlots > 0 && out.get(m).size() == maxQuota) membersAtMax++;
        }

        // 2. Assign remaining unassigned partitions to least-loaded members
        for (int p = 0; p < partitionCount; p++) {
            if (assigned.contains(p)) continue;
            String best = members.get(0);
            for (String m : members) {
                if (out.get(m).size() < out.get(best).size()) best = m;
            }
            out.get(best).add(p);
            assigned.add(p);
        }
    }

    private static Map<Integer, String> invert(Map<String, List<Integer>> assignment) {
        Map<Integer, String> owner = new LinkedHashMap<>();
        for (Map.Entry<String, List<Integer>> e : assignment.entrySet()) {
            for (int p : e.getValue()) owner.put(p, e.getKey());
        }
        return owner;
    }
}

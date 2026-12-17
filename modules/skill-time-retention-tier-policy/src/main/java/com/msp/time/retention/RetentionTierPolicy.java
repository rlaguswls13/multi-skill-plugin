package com.msp.time.retention;

import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.temporal.WeekFields;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Pure Java Grandfather-Father-Son (GFS) snapshot retention policy evaluator.
 * Selects the newest snapshot per daily, weekly, and monthly bucket up to configured tier limits.
 */
public final class RetentionTierPolicy {

    public record Snapshot(String id, Instant createdAt) {}

    public record RetentionDecision(List<Snapshot> keep, List<Snapshot> prune) {}

    private final int keepDaily;
    private final int keepWeekly;
    private final int keepMonthly;
    private final ZoneId zone;

    public RetentionTierPolicy(int keepDaily, int keepWeekly, int keepMonthly, ZoneId zone) {
        if (keepDaily < 0 || keepWeekly < 0 || keepMonthly < 0) {
            throw new IllegalArgumentException("Retention counts must be >= 0");
        }
        this.keepDaily = keepDaily;
        this.keepWeekly = keepWeekly;
        this.keepMonthly = keepMonthly;
        this.zone = Objects.requireNonNull(zone, "zone");
    }

    public RetentionDecision evaluate(List<Snapshot> snapshots) {
        Objects.requireNonNull(snapshots, "snapshots");
        List<Snapshot> desc = new ArrayList<>(snapshots);
        desc.sort(Comparator.comparing(Snapshot::createdAt).reversed().thenComparing(Snapshot::id));

        Set<String> keptIds = new LinkedHashSet<>();
        selectTier(desc, keepDaily, s -> {
            ZonedDateTime z = s.createdAt().atZone(zone);
            return z.toLocalDate().toString();
        }, keptIds);

        selectTier(desc, keepWeekly, s -> {
            ZonedDateTime z = s.createdAt().atZone(zone);
            int week = z.get(WeekFields.ISO.weekOfWeekBasedYear());
            int year = z.get(WeekFields.ISO.weekBasedYear());
            return String.format(Locale.ROOT, "%04d-W%02d", year, week);
        }, keptIds);

        selectTier(desc, keepMonthly, s -> {
            ZonedDateTime z = s.createdAt().atZone(zone);
            return String.format(Locale.ROOT, "%04d-%02d", z.getYear(), z.getMonthValue());
        }, keptIds);

        List<Snapshot> keep = new ArrayList<>();
        List<Snapshot> prune = new ArrayList<>();
        for (Snapshot s : desc) {
            if (keptIds.contains(s.id())) keep.add(s);
            else prune.add(s);
        }
        return new RetentionDecision(List.copyOf(keep), List.copyOf(prune));
    }

    private static void selectTier(
            List<Snapshot> descSnapshots,
            int limit,
            java.util.function.Function<Snapshot, String> bucketFn,
            Set<String> keptIds
    ) {
        if (limit == 0) return;
        Map<String, Snapshot> newestPerBucket = new LinkedHashMap<>();
        for (Snapshot s : descSnapshots) {
            String key = bucketFn.apply(s);
            newestPerBucket.putIfAbsent(key, s);
            if (newestPerBucket.size() >= limit) {
                break;
            }
        }
        for (Snapshot s : newestPerBucket.values()) {
            keptIds.add(s.id());
        }
    }
}

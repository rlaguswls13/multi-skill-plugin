package com.msp.time.dstsafecron;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.temporal.TemporalAdjusters;
import java.time.zone.ZoneOffsetTransition;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Pure Java 21 DST-safe zoned schedule calculator.
 *
 * <p>Explicitly classifies and resolves spring-forward gaps ({@link GapPolicy}) and
 * fall-back overlaps ({@link OverlapPolicy}) for any IANA {@link ZoneId} such as
 * {@code America/New_York}, {@code Europe/London}, or {@code Australia/Sydney}.
 */
public final class DstSafeScheduleCalculator {

    private DstSafeScheduleCalculator() {
    }

    /**
     * Classifies whether {@code localDateTime} in {@code zoneId} is normal, in a spring-forward gap,
     * or in a fall-back overlap.
     */
    public static DstEventKind classify(LocalDateTime localDateTime, ZoneId zoneId) {
        Objects.requireNonNull(localDateTime, "localDateTime must not be null");
        Objects.requireNonNull(zoneId, "zoneId must not be null");
        ZoneOffsetTransition transition = zoneId.getRules().getTransition(localDateTime);
        if (transition == null) {
            return DstEventKind.NORMAL;
        }
        return transition.isGap() ? DstEventKind.SPRING_FORWARD_GAP : DstEventKind.FALL_BACK_OVERLAP;
    }

    /**
     * Resolves a single wall-clock {@link LocalDateTime} in {@code zoneId} using explicit
     * {@link GapPolicy} and {@link OverlapPolicy}.
     */
    public static DstResolution resolve(
            LocalDateTime localDateTime,
            ZoneId zoneId,
            GapPolicy gapPolicy,
            OverlapPolicy overlapPolicy
    ) {
        Objects.requireNonNull(localDateTime, "localDateTime must not be null");
        Objects.requireNonNull(zoneId, "zoneId must not be null");
        Objects.requireNonNull(gapPolicy, "gapPolicy must not be null");
        Objects.requireNonNull(overlapPolicy, "overlapPolicy must not be null");

        ZoneOffsetTransition transition = zoneId.getRules().getTransition(localDateTime);
        if (transition == null) {
            ZonedDateTime normal = ZonedDateTime.of(localDateTime, zoneId);
            return new DstResolution(localDateTime, zoneId, DstEventKind.NORMAL, List.of(normal), false);
        }

        if (transition.isGap()) {
            return switch (gapPolicy) {
                case SHIFT_TO_TRANSITION_END -> new DstResolution(
                        localDateTime,
                        zoneId,
                        DstEventKind.SPRING_FORWARD_GAP,
                        List.of(ZonedDateTime.of(transition.getDateTimeAfter(), zoneId)),
                        false
                );
                case SHIFT_BY_GAP_DURATION -> new DstResolution(
                        localDateTime,
                        zoneId,
                        DstEventKind.SPRING_FORWARD_GAP,
                        List.of(ZonedDateTime.of(localDateTime.plus(transition.getDuration()), zoneId)),
                        false
                );
                case SKIP -> new DstResolution(
                        localDateTime,
                        zoneId,
                        DstEventKind.SPRING_FORWARD_GAP,
                        List.of(),
                        true
                );
            };
        }

        // Fall-back overlap
        ZonedDateTime earlier = ZonedDateTime.ofLocal(localDateTime, zoneId, transition.getOffsetBefore());
        ZonedDateTime later = ZonedDateTime.ofLocal(localDateTime, zoneId, transition.getOffsetAfter());

        List<ZonedDateTime> resolved = switch (overlapPolicy) {
            case PREFER_EARLIER_OFFSET -> List.of(earlier);
            case PREFER_LATER_OFFSET -> List.of(later);
            case FIRE_BOTH -> List.of(earlier, later);
        };
        return new DstResolution(localDateTime, zoneId, DstEventKind.FALL_BACK_OVERLAP, resolved, false);
    }

    /**
     * Calculates the next {@code count} daily executions at {@code targetLocalTime} in {@code zoneId},
     * strictly after {@code after}, applying explicit DST gap and overlap policies.
     */
    public static List<ZonedDateTime> nextDailyExecutions(
            ZonedDateTime after,
            LocalTime targetLocalTime,
            ZoneId zoneId,
            int count,
            GapPolicy gapPolicy,
            OverlapPolicy overlapPolicy
    ) {
        Objects.requireNonNull(after, "after must not be null");
        Objects.requireNonNull(targetLocalTime, "targetLocalTime must not be null");
        Objects.requireNonNull(zoneId, "zoneId must not be null");
        Objects.requireNonNull(gapPolicy, "gapPolicy must not be null");
        Objects.requireNonNull(overlapPolicy, "overlapPolicy must not be null");
        if (count < 0) {
            throw new IllegalArgumentException("count must be >= 0, got: " + count);
        }
        if (count == 0) {
            return List.of();
        }

        Instant afterInstant = after.toInstant();
        LocalDate date = after.withZoneSameInstant(zoneId).toLocalDate();
        List<ZonedDateTime> results = new ArrayList<>(count);

        while (results.size() < count) {
            DstResolution resolution = resolve(LocalDateTime.of(date, targetLocalTime), zoneId, gapPolicy, overlapPolicy);
            for (ZonedDateTime exec : resolution.resolvedExecutions()) {
                if (exec.toInstant().isAfter(afterInstant)) {
                    results.add(exec);
                    if (results.size() == count) {
                        break;
                    }
                }
            }
            date = date.plusDays(1);
        }
        return List.copyOf(results);
    }

    /**
     * Calculates the next {@code count} weekly executions on {@code dayOfWeek} at {@code targetLocalTime}
     * in {@code zoneId}, strictly after {@code after}, applying explicit DST gap and overlap policies.
     */
    public static List<ZonedDateTime> nextWeeklyExecutions(
            ZonedDateTime after,
            DayOfWeek dayOfWeek,
            LocalTime targetLocalTime,
            ZoneId zoneId,
            int count,
            GapPolicy gapPolicy,
            OverlapPolicy overlapPolicy
    ) {
        Objects.requireNonNull(after, "after must not be null");
        Objects.requireNonNull(dayOfWeek, "dayOfWeek must not be null");
        Objects.requireNonNull(targetLocalTime, "targetLocalTime must not be null");
        Objects.requireNonNull(zoneId, "zoneId must not be null");
        Objects.requireNonNull(gapPolicy, "gapPolicy must not be null");
        Objects.requireNonNull(overlapPolicy, "overlapPolicy must not be null");
        if (count < 0) {
            throw new IllegalArgumentException("count must be >= 0, got: " + count);
        }
        if (count == 0) {
            return List.of();
        }

        Instant afterInstant = after.toInstant();
        LocalDate date = after.withZoneSameInstant(zoneId)
                .toLocalDate()
                .with(TemporalAdjusters.nextOrSame(dayOfWeek));
        List<ZonedDateTime> results = new ArrayList<>(count);

        while (results.size() < count) {
            DstResolution resolution = resolve(LocalDateTime.of(date, targetLocalTime), zoneId, gapPolicy, overlapPolicy);
            for (ZonedDateTime exec : resolution.resolvedExecutions()) {
                if (exec.toInstant().isAfter(afterInstant)) {
                    results.add(exec);
                    if (results.size() == count) {
                        break;
                    }
                }
            }
            date = date.plusWeeks(1);
        }
        return List.copyOf(results);
    }
}

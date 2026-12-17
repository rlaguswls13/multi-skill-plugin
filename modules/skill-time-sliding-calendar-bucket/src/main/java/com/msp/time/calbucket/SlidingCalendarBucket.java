package com.msp.time.calbucket;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Pure Java timezone-aware calendar bucket generator and resolver (HOURLY, DAILY, WEEKLY, MONTHLY).
 */
public final class SlidingCalendarBucket {

    public enum Granularity { HOURLY, DAILY, WEEKLY, MONTHLY }

    public record Bucket(Instant startInclusive, Instant endExclusive, String label) {
        public boolean contains(Instant instant) {
            return !instant.isBefore(startInclusive) && instant.isBefore(endExclusive);
        }
    }

    private SlidingCalendarBucket() {
    }

    public static Bucket bucketOf(Instant instant, ZoneId zone, Granularity granularity) {
        Objects.requireNonNull(instant, "instant");
        Objects.requireNonNull(zone, "zone");
        Objects.requireNonNull(granularity, "granularity");
        ZonedDateTime zdt = instant.atZone(zone);
        ZonedDateTime start;
        ZonedDateTime end;
        String label;
        switch (granularity) {
            case HOURLY -> {
                start = zdt.truncatedTo(ChronoUnit.HOURS);
                end = start.plusHours(1);
                label = String.format("%04d-%02d-%02dT%02d", start.getYear(), start.getMonthValue(), start.getDayOfMonth(), start.getHour());
            }
            case DAILY -> {
                start = zdt.toLocalDate().atStartOfDay(zone);
                end = start.plusDays(1);
                label = start.toLocalDate().toString();
            }
            case WEEKLY -> {
                start = zdt.toLocalDate().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).atStartOfDay(zone);
                end = start.plusWeeks(1);
                label = "W-" + start.toLocalDate();
            }
            case MONTHLY -> {
                start = zdt.toLocalDate().withDayOfMonth(1).atStartOfDay(zone);
                end = start.plusMonths(1);
                label = String.format("%04d-%02d", start.getYear(), start.getMonthValue());
            }
            default -> throw new IllegalStateException("Unexpected granularity");
        }
        return new Bucket(start.toInstant(), end.toInstant(), label);
    }

    public static List<Bucket> recentBuckets(Instant now, ZoneId zone, Granularity granularity, int count) {
        if (count <= 0) throw new IllegalArgumentException("count must be > 0");
        List<Bucket> reversed = new ArrayList<>(count);
        Bucket current = bucketOf(now, zone, granularity);
        reversed.add(current);
        for (int i = 1; i < count; i++) {
            current = bucketOf(current.startInclusive().minusSeconds(1), zone, granularity);
            reversed.add(current);
        }
        List<Bucket> chronological = new ArrayList<>(count);
        for (int i = reversed.size() - 1; i >= 0; i--) {
            chronological.add(reversed.get(i));
        }
        return List.copyOf(chronological);
    }
}

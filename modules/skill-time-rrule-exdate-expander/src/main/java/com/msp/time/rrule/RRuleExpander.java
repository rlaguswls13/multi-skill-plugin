package com.msp.time.rrule;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;

/**
 * Expands RFC 5545 {@code RRULE} recurrences combined with {@code RDATE} additions and
 * {@code EXDATE} exclusions into a deduplicated, chronologically sorted list of occurrences.
 */
public final class RRuleExpander {

    public static final int DEFAULT_MAX_OCCURRENCES = 10_000;
    private static final int MAX_PERIOD_ITERATIONS = 200_000;

    private RRuleExpander() {
    }

    public static List<ZonedDateTime> expand(
            ZonedDateTime dtStart,
            String rruleExpression,
            Collection<ZonedDateTime> rDates,
            Collection<ZonedDateTime> exDates,
            ZonedDateTime rangeStart,
            ZonedDateTime rangeEnd,
            int maxOccurrences
    ) {
        RRule rule = (rruleExpression == null || rruleExpression.isBlank()) ? null : RRule.parse(rruleExpression);
        return expand(dtStart, rule, rDates, exDates, rangeStart, rangeEnd, maxOccurrences);
    }

    public static List<ZonedDateTime> expand(
            ZonedDateTime dtStart,
            RRule rrule,
            ZonedDateTime rangeStart,
            ZonedDateTime rangeEnd,
            int maxOccurrences
    ) {
        return expand(dtStart, rrule, List.of(), List.of(), rangeStart, rangeEnd, maxOccurrences);
    }

    /**
     * Expands occurrences from {@code dtStart} using {@code rrule}, adds {@code rDates},
     * excludes {@code exDates} (matched by {@link Instant}), deduplicates, and sorts chronologically.
     */
    public static List<ZonedDateTime> expand(
            ZonedDateTime dtStart,
            RRule rrule,
            Collection<ZonedDateTime> rDates,
            Collection<ZonedDateTime> exDates,
            ZonedDateTime rangeStart,
            ZonedDateTime rangeEnd,
            int maxOccurrences
    ) {
        Objects.requireNonNull(dtStart, "dtStart must not be null");
        if (maxOccurrences < 1) {
            throw new IllegalArgumentException("maxOccurrences must be >= 1");
        }
        if (rangeStart != null && rangeEnd != null && rangeEnd.toInstant().isBefore(rangeStart.toInstant())) {
            throw new IllegalArgumentException("rangeEnd must not be before rangeStart");
        }

        Set<Instant> excludedInstants = new HashSet<>();
        if (exDates != null) {
            for (ZonedDateTime ex : exDates) {
                if (ex != null) {
                    excludedInstants.add(ex.toInstant());
                }
            }
        }

        Map<Instant, ZonedDateTime> byInstant = new LinkedHashMap<>();

        if (rrule == null) {
            addIfInRangeAndNotExcluded(byInstant, dtStart, excludedInstants, rangeStart, rangeEnd);
        } else {
            List<ZonedDateTime> generated = generateRRuleOccurrences(dtStart, rrule, rangeEnd, maxOccurrences);
            for (ZonedDateTime occ : generated) {
                addIfInRangeAndNotExcluded(byInstant, occ, excludedInstants, rangeStart, rangeEnd);
            }
        }

        if (rDates != null) {
            for (ZonedDateTime rDate : rDates) {
                if (rDate != null) {
                    addIfInRangeAndNotExcluded(byInstant, rDate, excludedInstants, rangeStart, rangeEnd);
                }
            }
        }

        List<ZonedDateTime> result = new ArrayList<>(byInstant.values());
        result.sort(Comparator.comparing(ZonedDateTime::toInstant));
        if (result.size() > maxOccurrences) {
            return List.copyOf(result.subList(0, maxOccurrences));
        }
        return List.copyOf(result);
    }

    private static void addIfInRangeAndNotExcluded(
            Map<Instant, ZonedDateTime> target,
            ZonedDateTime candidate,
            Set<Instant> excluded,
            ZonedDateTime rangeStart,
            ZonedDateTime rangeEnd
    ) {
        Instant inst = candidate.toInstant();
        if (excluded.contains(inst)) {
            return;
        }
        if (rangeStart != null && inst.isBefore(rangeStart.toInstant())) {
            return;
        }
        if (rangeEnd != null && inst.isAfter(rangeEnd.toInstant())) {
            return;
        }
        target.putIfAbsent(inst, candidate);
    }

    private static List<ZonedDateTime> generateRRuleOccurrences(
            ZonedDateTime dtStart,
            RRule rrule,
            ZonedDateTime rangeEnd,
            int maxOccurrences
    ) {
        List<ZonedDateTime> results = new ArrayList<>();
        ZoneId zone = dtStart.getZone();
        LocalTime time = dtStart.toLocalTime();
        Instant startInstant = dtStart.toInstant();
        Instant effectiveEnd = computeEffectiveEnd(rrule.until(), rangeEnd);
        int limit = rrule.count() != null ? Math.min(rrule.count(), maxOccurrences) : maxOccurrences;

        LocalDate cursorDate = dtStart.toLocalDate();
        int periodIndex = 0;

        while (results.size() < limit && periodIndex < MAX_PERIOD_ITERATIONS) {
            List<LocalDate> periodDates = candidatesForPeriod(cursorDate, periodIndex, rrule);
            boolean exceededEnd = false;

            for (LocalDate d : periodDates) {
                if (!rrule.byMonth().isEmpty() && !rrule.byMonth().contains(d.getMonthValue())) {
                    continue;
                }
                ZonedDateTime candidate = ZonedDateTime.of(d, time, zone);
                Instant inst = candidate.toInstant();
                if (inst.isBefore(startInstant)) {
                    continue;
                }
                if (effectiveEnd != null && inst.isAfter(effectiveEnd)) {
                    exceededEnd = true;
                    break;
                }
                results.add(candidate);
                if (results.size() >= limit) {
                    break;
                }
            }

            if (exceededEnd) {
                break;
            }
            if (effectiveEnd != null && periodStartDate(cursorDate, periodIndex + 1, rrule)
                    .atTime(LocalTime.MIN).atZone(zone).toInstant().isAfter(effectiveEnd)) {
                break;
            }
            periodIndex++;
        }

        return results;
    }

    private static Instant computeEffectiveEnd(ZonedDateTime until, ZonedDateTime rangeEnd) {
        if (until == null && rangeEnd == null) {
            return null;
        }
        if (until == null) {
            return rangeEnd.toInstant();
        }
        if (rangeEnd == null) {
            return until.toInstant();
        }
        return until.toInstant().isBefore(rangeEnd.toInstant()) ? until.toInstant() : rangeEnd.toInstant();
    }

    private static LocalDate periodStartDate(LocalDate base, int periodIndex, RRule rrule) {
        long step = (long) periodIndex * rrule.interval();
        return switch (rrule.frequency()) {
            case DAILY -> base.plusDays(step);
            case WEEKLY -> startOfWeek(base, rrule.weekStart()).plusWeeks(step);
            case MONTHLY -> base.withDayOfMonth(1).plusMonths(step);
            case YEARLY -> LocalDate.of(base.getYear(), 1, 1).plusYears(step);
        };
    }

    private static List<LocalDate> candidatesForPeriod(LocalDate base, int periodIndex, RRule rrule) {
        long step = (long) periodIndex * rrule.interval();
        return switch (rrule.frequency()) {
            case DAILY -> {
                LocalDate d = base.plusDays(step);
                if (!rrule.byDay().isEmpty() && !matchesDayOfWeek(d.getDayOfWeek(), rrule.byDay())) {
                    yield List.of();
                }
                if (!rrule.byMonthDay().isEmpty() && !matchesMonthDay(d, rrule.byMonthDay())) {
                    yield List.of();
                }
                yield List.of(d);
            }
            case WEEKLY -> {
                LocalDate weekStart = startOfWeek(base, rrule.weekStart()).plusWeeks(step);
                if (rrule.byDay().isEmpty()) {
                    yield List.of(base.plusWeeks(step));
                }
                TreeSet<LocalDate> dates = new TreeSet<>();
                for (int offset = 0; offset < 7; offset++) {
                    LocalDate d = weekStart.plusDays(offset);
                    if (matchesDayOfWeek(d.getDayOfWeek(), rrule.byDay())) {
                        dates.add(d);
                    }
                }
                yield new ArrayList<>(dates);
            }
            case MONTHLY -> {
                YearMonth ym = YearMonth.from(base).plusMonths(step);
                yield candidatesForMonth(ym, base.getDayOfMonth(), rrule.byDay(), rrule.byMonthDay());
            }
            case YEARLY -> {
                int year = base.getYear() + (int) step;
                List<Integer> months = rrule.byMonth().isEmpty()
                        ? List.of(base.getMonthValue())
                        : rrule.byMonth();
                TreeSet<LocalDate> dates = new TreeSet<>();
                for (int m : months) {
                    YearMonth ym = YearMonth.of(year, m);
                    dates.addAll(candidatesForMonth(ym, base.getDayOfMonth(), rrule.byDay(), rrule.byMonthDay()));
                }
                yield new ArrayList<>(dates);
            }
        };
    }

    private static List<LocalDate> candidatesForMonth(
            YearMonth ym,
            int defaultDayOfMonth,
            List<ByDayRule> byDay,
            List<Integer> byMonthDay
    ) {
        TreeSet<LocalDate> dates = new TreeSet<>();
        int daysInMonth = ym.lengthOfMonth();

        if (!byDay.isEmpty()) {
            for (ByDayRule rule : byDay) {
                List<LocalDate> matching = allDaysOfWeekInMonth(ym, rule.dayOfWeek());
                if (rule.ordinal() == null) {
                    dates.addAll(matching);
                } else if (rule.ordinal() > 0 && rule.ordinal() <= matching.size()) {
                    dates.add(matching.get(rule.ordinal() - 1));
                } else if (rule.ordinal() < 0 && -rule.ordinal() <= matching.size()) {
                    dates.add(matching.get(matching.size() + rule.ordinal()));
                }
            }
            if (!byMonthDay.isEmpty()) {
                dates.removeIf(d -> !matchesMonthDay(d, byMonthDay));
            }
        } else if (!byMonthDay.isEmpty()) {
            for (int dom : byMonthDay) {
                int resolved = dom > 0 ? dom : daysInMonth + 1 + dom;
                if (resolved >= 1 && resolved <= daysInMonth) {
                    dates.add(ym.atDay(resolved));
                }
            }
        } else {
            if (defaultDayOfMonth <= daysInMonth) {
                dates.add(ym.atDay(defaultDayOfMonth));
            }
        }
        return new ArrayList<>(dates);
    }

    private static List<LocalDate> allDaysOfWeekInMonth(YearMonth ym, DayOfWeek dow) {
        List<LocalDate> list = new ArrayList<>();
        LocalDate d = ym.atDay(1);
        int days = ym.lengthOfMonth();
        for (int i = 0; i < days; i++) {
            LocalDate cur = d.plusDays(i);
            if (cur.getDayOfWeek() == dow) {
                list.add(cur);
            }
        }
        return list;
    }

    private static LocalDate startOfWeek(LocalDate date, DayOfWeek weekStart) {
        int diff = (date.getDayOfWeek().getValue() - weekStart.getValue() + 7) % 7;
        return date.minusDays(diff);
    }

    private static boolean matchesDayOfWeek(DayOfWeek dow, List<ByDayRule> rules) {
        for (ByDayRule r : rules) {
            if (r.dayOfWeek() == dow) {
                return true;
            }
        }
        return false;
    }

    private static boolean matchesMonthDay(LocalDate date, List<Integer> byMonthDay) {
        int len = date.lengthOfMonth();
        for (int dom : byMonthDay) {
            int resolved = dom > 0 ? dom : len + 1 + dom;
            if (date.getDayOfMonth() == resolved) {
                return true;
            }
        }
        return false;
    }
}

package com.msp.time.isoweek;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.Month;
import java.time.temporal.IsoFields;
import java.time.temporal.TemporalAdjusters;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * ISO-8601 week-date ({@code YYYY-Www-D}) formatter/parser, week range calculator,
 * and calendar quarter boundary utility.
 */
public final class Iso8601WorkweekCalculator {

    public record IsoWeekDate(int weekYear, int week, int dayOfWeek) {
        public String format() {
            return String.format("%04d-W%02d-%d", weekYear, week, dayOfWeek);
        }
    }

    public record DateRange(LocalDate startInclusive, LocalDate endInclusive) {}

    private static final Pattern ISO_WEEK_PATTERN = Pattern.compile("^(\\d{4})-W(0[1-9]|[1-4]\\d|5[0-3])-([1-7])$");

    private Iso8601WorkweekCalculator() {}

    public static IsoWeekDate fromLocalDate(LocalDate date) {
        Objects.requireNonNull(date, "date cannot be null");
        return new IsoWeekDate(
                date.get(IsoFields.WEEK_BASED_YEAR),
                date.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR),
                date.getDayOfWeek().getValue());
    }

    public static LocalDate parseIsoWeekDate(String isoWeekDate) {
        Objects.requireNonNull(isoWeekDate, "isoWeekDate cannot be null");
        Matcher m = ISO_WEEK_PATTERN.matcher(isoWeekDate.trim());
        if (!m.matches()) {
            throw new IllegalArgumentException("Invalid ISO-8601 week date: " + isoWeekDate);
        }
        int year = Integer.parseInt(m.group(1));
        int week = Integer.parseInt(m.group(2));
        int dow = Integer.parseInt(m.group(3));
        if (week > weeksInYear(year)) {
            throw new IllegalArgumentException("Year " + year + " does not have week " + week);
        }
        LocalDate jan4 = LocalDate.of(year, Month.JANUARY, 4);
        LocalDate week1Mon = jan4.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        return week1Mon.plusWeeks(week - 1L).plusDays(dow - 1L);
    }

    public static int weeksInYear(int weekYear) {
        LocalDate dec28 = LocalDate.of(weekYear, Month.DECEMBER, 28);
        return dec28.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR);
    }

    public static DateRange weekRange(int weekYear, int week) {
        LocalDate mon = parseIsoWeekDate(String.format("%04d-W%02d-1", weekYear, week));
        return new DateRange(mon, mon.plusDays(6));
    }

    public static int quarterOf(LocalDate date) {
        Objects.requireNonNull(date, "date cannot be null");
        return date.get(IsoFields.QUARTER_OF_YEAR);
    }

    public static DateRange quarterRange(int year, int quarter) {
        if (quarter < 1 || quarter > 4) {
            throw new IllegalArgumentException("quarter must be 1..4");
        }
        int startMonth = (quarter - 1) * 3 + 1;
        LocalDate start = LocalDate.of(year, startMonth, 1);
        LocalDate end = start.plusMonths(3).minusDays(1);
        return new DateRange(start, end);
    }
}

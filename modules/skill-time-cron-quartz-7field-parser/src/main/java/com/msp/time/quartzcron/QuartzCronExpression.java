package com.msp.time.quartzcron;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Pure Java 21 Quartz 6/7-field cron expression parser and next-execution calculator.
 *
 * <p>Format: {@code second minute hour day-of-month month day-of-week [year]}
 * <p>Supports standard wildcards ({@code *}, {@code ,}, {@code -}, {@code /}), named months
 * ({@code JAN-DEC}), named days of week ({@code SUN-SAT}, where {@code 1=SUN..7=SAT}),
 * and Quartz special characters ({@code ?}, {@code L}, {@code L-n}, {@code LW}, {@code nW},
 * {@code dowL}, {@code dow#nth}).
 */
public final class QuartzCronExpression {

    private static final int MIN_YEAR = 1970;
    private static final int MAX_YEAR = 2099;

    private static final Map<String, Integer> MONTH_NAMES = Map.ofEntries(
            Map.entry("JAN", 1), Map.entry("FEB", 2), Map.entry("MAR", 3), Map.entry("APR", 4),
            Map.entry("MAY", 5), Map.entry("JUN", 6), Map.entry("JUL", 7), Map.entry("AUG", 8),
            Map.entry("SEP", 9), Map.entry("OCT", 10), Map.entry("NOV", 11), Map.entry("DEC", 12)
    );

    private static final Map<String, Integer> DOW_NAMES = Map.of(
            "SUN", 1, "MON", 2, "TUE", 3, "WED", 4, "THU", 5, "FRI", 6, "SAT", 7
    );

    private final String expression;
    private final BitSet seconds;
    private final BitSet minutes;
    private final BitSet hours;
    private final DomMatcher domMatcher;
    private final BitSet months;
    private final DowMatcher dowMatcher;
    private final BitSet years;
    private final int maxYear;

    private QuartzCronExpression(
            String expression,
            BitSet seconds,
            BitSet minutes,
            BitSet hours,
            DomMatcher domMatcher,
            BitSet months,
            DowMatcher dowMatcher,
            BitSet years,
            int maxYear
    ) {
        this.expression = expression;
        this.seconds = seconds;
        this.minutes = minutes;
        this.hours = hours;
        this.domMatcher = domMatcher;
        this.months = months;
        this.dowMatcher = dowMatcher;
        this.years = years;
        this.maxYear = maxYear;
    }

    /**
     * Parses a 6-field or 7-field Quartz cron expression.
     *
     * @throws IllegalArgumentException if the expression is null, blank, or syntactically invalid
     */
    public static QuartzCronExpression parse(String expression) {
        if (expression == null || expression.isBlank()) {
            throw new IllegalArgumentException("Quartz cron expression must not be null or blank");
        }
        String trimmed = expression.trim();
        String[] parts = trimmed.split("\\s+");
        if (parts.length != 6 && parts.length != 7) {
            throw new IllegalArgumentException(
                    "Quartz cron expression must have 6 or 7 fields, got " + parts.length + ": " + trimmed);
        }

        BitSet seconds = parseNumericField(parts[0], 0, 59, Map.of(), "second");
        BitSet minutes = parseNumericField(parts[1], 0, 59, Map.of(), "minute");
        BitSet hours = parseNumericField(parts[2], 0, 23, Map.of(), "hour");

        String domRaw = parts[3].toUpperCase(Locale.ROOT);
        String monthRaw = parts[4].toUpperCase(Locale.ROOT);
        String dowRaw = parts[5].toUpperCase(Locale.ROOT);
        String yearRaw = parts.length == 7 ? parts[6] : "*";

        boolean domQuestion = "?".equals(domRaw);
        boolean dowQuestion = "?".equals(dowRaw);
        if (domQuestion && dowQuestion) {
            throw new IllegalArgumentException("Both day-of-month and day-of-week cannot be '?'");
        }
        if (!domQuestion && !dowQuestion) {
            throw new IllegalArgumentException(
                    "Exactly one of day-of-month or day-of-week must be '?' in Quartz cron: " + trimmed);
        }

        DomMatcher domMatcher = parseDomField(domRaw);
        BitSet months = parseNumericField(monthRaw, 1, 12, MONTH_NAMES, "month");
        DowMatcher dowMatcher = parseDowField(dowRaw);
        BitSet years = parseNumericField(yearRaw, MIN_YEAR, MAX_YEAR, Map.of(), "year");

        int maxYear = years.previousSetBit(MAX_YEAR);
        if (maxYear < MIN_YEAR) {
            throw new IllegalArgumentException("Year field matches no valid years: " + yearRaw);
        }

        return new QuartzCronExpression(trimmed, seconds, minutes, hours, domMatcher, months, dowMatcher, years, maxYear);
    }

    /**
     * Returns {@code true} if the given expression is a valid 6- or 7-field Quartz cron expression.
     */
    public static boolean isValid(String expression) {
        try {
            parse(expression);
            return true;
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }

    public String expression() {
        return expression;
    }

    /**
     * Returns {@code true} if the given {@link ZonedDateTime} matches all fields of this expression.
     */
    public boolean matches(ZonedDateTime dateTime) {
        Objects.requireNonNull(dateTime, "dateTime must not be null");
        int year = dateTime.getYear();
        if (year < MIN_YEAR || year > MAX_YEAR || !years.get(year)) {
            return false;
        }
        if (!months.get(dateTime.getMonthValue())) {
            return false;
        }
        LocalDate date = dateTime.toLocalDate();
        if (!domMatcher.matches(date) || !dowMatcher.matches(date)) {
            return false;
        }
        return hours.get(dateTime.getHour())
                && minutes.get(dateTime.getMinute())
                && seconds.get(dateTime.getSecond());
    }

    /**
     * Calculates the next execution strictly after {@code after}, preserving {@code after}'s {@link ZoneId}.
     *
     * @return next matching {@link ZonedDateTime}, or {@link Optional#empty()} if no future match exists within 1970..2099
     */
    public Optional<ZonedDateTime> nextExecution(ZonedDateTime after) {
        Objects.requireNonNull(after, "after must not be null");
        ZoneId zone = after.getZone();
        ZonedDateTime candidate = after.truncatedTo(ChronoUnit.SECONDS).plusSeconds(1);

        while (candidate.getYear() <= maxYear) {
            int year = candidate.getYear();
            if (year < MIN_YEAR) {
                int nextYear = years.nextSetBit(MIN_YEAR);
                if (nextYear < 0) {
                    return Optional.empty();
                }
                candidate = ZonedDateTime.of(LocalDate.of(nextYear, 1, 1), LocalTime.MIDNIGHT, zone);
                continue;
            }
            if (!years.get(year)) {
                int nextYear = years.nextSetBit(year + 1);
                if (nextYear < 0 || nextYear > maxYear) {
                    return Optional.empty();
                }
                candidate = ZonedDateTime.of(LocalDate.of(nextYear, 1, 1), LocalTime.MIDNIGHT, zone);
                continue;
            }

            int month = candidate.getMonthValue();
            if (!months.get(month)) {
                int nextMonth = months.nextSetBit(month + 1);
                if (nextMonth < 0) {
                    int nextYear = years.nextSetBit(year + 1);
                    if (nextYear < 0 || nextYear > maxYear) {
                        return Optional.empty();
                    }
                    candidate = ZonedDateTime.of(LocalDate.of(nextYear, 1, 1), LocalTime.MIDNIGHT, zone);
                } else {
                    candidate = ZonedDateTime.of(LocalDate.of(year, nextMonth, 1), LocalTime.MIDNIGHT, zone);
                }
                continue;
            }

            LocalDate date = candidate.toLocalDate();
            if (!domMatcher.matches(date) || !dowMatcher.matches(date)) {
                candidate = ZonedDateTime.of(date.plusDays(1), LocalTime.MIDNIGHT, zone);
                continue;
            }

            int hour = candidate.getHour();
            if (!hours.get(hour)) {
                int nextHour = hours.nextSetBit(hour + 1);
                if (nextHour < 0) {
                    candidate = ZonedDateTime.of(date.plusDays(1), LocalTime.MIDNIGHT, zone);
                } else {
                    candidate = ZonedDateTime.of(date, LocalTime.of(nextHour, 0, 0), zone);
                }
                continue;
            }

            int minute = candidate.getMinute();
            if (!minutes.get(minute)) {
                int nextMinute = minutes.nextSetBit(minute + 1);
                if (nextMinute < 0) {
                    int nextHour = hours.nextSetBit(hour + 1);
                    if (nextHour < 0) {
                        candidate = ZonedDateTime.of(date.plusDays(1), LocalTime.MIDNIGHT, zone);
                    } else {
                        candidate = ZonedDateTime.of(date, LocalTime.of(nextHour, 0, 0), zone);
                    }
                } else {
                    candidate = ZonedDateTime.of(date, LocalTime.of(hour, nextMinute, 0), zone);
                }
                continue;
            }

            int second = candidate.getSecond();
            if (!seconds.get(second)) {
                int nextSecond = seconds.nextSetBit(second + 1);
                if (nextSecond < 0) {
                    int nextMinute = minutes.nextSetBit(minute + 1);
                    if (nextMinute < 0) {
                        int nextHour = hours.nextSetBit(hour + 1);
                        if (nextHour < 0) {
                            candidate = ZonedDateTime.of(date.plusDays(1), LocalTime.MIDNIGHT, zone);
                        } else {
                            candidate = ZonedDateTime.of(date, LocalTime.of(nextHour, 0, 0), zone);
                        }
                    } else {
                        candidate = ZonedDateTime.of(date, LocalTime.of(hour, nextMinute, 0), zone);
                    }
                } else {
                    candidate = ZonedDateTime.of(date, LocalTime.of(hour, minute, nextSecond), zone);
                }
                continue;
            }

            if (candidate.isAfter(after)) {
                return Optional.of(candidate);
            }
            candidate = candidate.plusSeconds(1);
        }

        return Optional.empty();
    }

    /**
     * Calculates up to {@code count} consecutive executions strictly after {@code after}.
     */
    public List<ZonedDateTime> nextExecutions(ZonedDateTime after, int count) {
        Objects.requireNonNull(after, "after must not be null");
        if (count < 0) {
            throw new IllegalArgumentException("count must be >= 0");
        }
        List<ZonedDateTime> results = new ArrayList<>(count);
        ZonedDateTime cursor = after;
        for (int i = 0; i < count; i++) {
            Optional<ZonedDateTime> next = nextExecution(cursor);
            if (next.isEmpty()) {
                break;
            }
            ZonedDateTime exec = next.get();
            results.add(exec);
            cursor = exec;
        }
        return List.copyOf(results);
    }

    // --- Field parsers ---

    private static BitSet parseNumericField(
            String raw,
            int min,
            int max,
            Map<String, Integer> aliases,
            String fieldName
    ) {
        String upper = raw.toUpperCase(Locale.ROOT);
        if (upper.contains("?")) {
            throw new IllegalArgumentException("'?' is not allowed in " + fieldName + " field: " + raw);
        }
        BitSet bits = new BitSet(max + 1);
        String[] segments = upper.split(",", -1);
        for (String segment : segments) {
            if (segment.isEmpty()) {
                throw new IllegalArgumentException("Empty segment in " + fieldName + " field: " + raw);
            }
            int step = 1;
            String base = segment;
            int slashIdx = segment.indexOf('/');
            if (slashIdx >= 0) {
                if (segment.indexOf('/', slashIdx + 1) >= 0) {
                    throw new IllegalArgumentException("Multiple '/' in " + fieldName + " field: " + raw);
                }
                base = segment.substring(0, slashIdx);
                String stepStr = segment.substring(slashIdx + 1);
                step = parsePositiveInt(stepStr, fieldName + " step");
            }

            int start;
            int end;
            if ("*".equals(base)) {
                start = min;
                end = max;
            } else if (base.contains("-")) {
                String[] range = base.split("-", -1);
                if (range.length != 2) {
                    throw new IllegalArgumentException("Invalid range in " + fieldName + " field: " + segment);
                }
                start = parseTokenValue(range[0], min, max, aliases, fieldName);
                end = parseTokenValue(range[1], min, max, aliases, fieldName);
                if (start > end) {
                    throw new IllegalArgumentException("Range start > end in " + fieldName + " field: " + segment);
                }
            } else {
                start = parseTokenValue(base, min, max, aliases, fieldName);
                end = (slashIdx >= 0) ? max : start;
            }

            for (int v = start; v <= end; v += step) {
                bits.set(v);
            }
        }
        return bits;
    }

    private static int parseTokenValue(
            String token,
            int min,
            int max,
            Map<String, Integer> aliases,
            String fieldName
    ) {
        if (token.isEmpty()) {
            throw new IllegalArgumentException("Empty value in " + fieldName + " field");
        }
        Integer aliased = aliases.get(token);
        int value = aliased != null ? aliased : parseInt(token, fieldName);
        if (value < min || value > max) {
            throw new IllegalArgumentException(
                    fieldName + " value out of range [" + min + ".." + max + "]: " + token);
        }
        return value;
    }

    private static int parsePositiveInt(String token, String fieldName) {
        int val = parseInt(token, fieldName);
        if (val <= 0) {
            throw new IllegalArgumentException(fieldName + " must be > 0: " + token);
        }
        return val;
    }

    private static int parseInt(String token, String fieldName) {
        try {
            return Integer.parseInt(token);
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("Invalid integer in " + fieldName + ": " + token, ex);
        }
    }

    private static DomMatcher parseDomField(String domRaw) {
        if ("?".equals(domRaw)) {
            return date -> true;
        }
        if ("L".equals(domRaw)) {
            return date -> date.getDayOfMonth() == date.lengthOfMonth();
        }
        if ("LW".equals(domRaw)) {
            return date -> date.getDayOfMonth() == lastWeekdayOfMonth(date.getYear(), date.getMonthValue());
        }
        if (domRaw.startsWith("L-")) {
            int offset = parseInt(domRaw.substring(2), "day-of-month L-offset");
            if (offset < 1 || offset > 30) {
                throw new IllegalArgumentException("L-offset must be between 1 and 30: " + domRaw);
            }
            return date -> {
                int target = date.lengthOfMonth() - offset;
                return target >= 1 && date.getDayOfMonth() == target;
            };
        }
        if (domRaw.endsWith("W")) {
            int day = parseInt(domRaw.substring(0, domRaw.length() - 1), "day-of-month W");
            if (day < 1 || day > 31) {
                throw new IllegalArgumentException("Nearest weekday target must be in 1..31: " + domRaw);
            }
            return date -> {
                int len = date.lengthOfMonth();
                if (day > len) {
                    return false;
                }
                return date.getDayOfMonth() == nearestWeekdayInMonth(date.getYear(), date.getMonthValue(), day);
            };
        }
        BitSet days = parseNumericField(domRaw, 1, 31, Map.of(), "day-of-month");
        return date -> days.get(date.getDayOfMonth());
    }

    private static DowMatcher parseDowField(String dowRaw) {
        if ("?".equals(dowRaw)) {
            return date -> true;
        }
        if ("L".equals(dowRaw)) {
            return date -> toQuartzDow(date.getDayOfWeek()) == 7;
        }
        if (dowRaw.endsWith("L")) {
            String prefix = dowRaw.substring(0, dowRaw.length() - 1);
            int targetDow = parseTokenValue(prefix, 1, 7, DOW_NAMES, "day-of-week L");
            return date -> toQuartzDow(date.getDayOfWeek()) == targetDow
                    && date.plusDays(7).getMonthValue() != date.getMonthValue();
        }
        if (dowRaw.contains("#")) {
            String[] hashParts = dowRaw.split("#", -1);
            if (hashParts.length != 2) {
                throw new IllegalArgumentException("Invalid '#' syntax in day-of-week: " + dowRaw);
            }
            int targetDow = parseTokenValue(hashParts[0], 1, 7, DOW_NAMES, "day-of-week #");
            int nth = parseInt(hashParts[1], "day-of-week #nth");
            if (nth < 1 || nth > 5) {
                throw new IllegalArgumentException("Nth weekday '#' must be between 1 and 5: " + dowRaw);
            }
            return date -> toQuartzDow(date.getDayOfWeek()) == targetDow
                    && ((date.getDayOfMonth() - 1) / 7 + 1) == nth;
        }
        BitSet dows = parseNumericField(dowRaw, 1, 7, DOW_NAMES, "day-of-week");
        return date -> dows.get(toQuartzDow(date.getDayOfWeek()));
    }

    private static int toQuartzDow(DayOfWeek dow) {
        return dow == DayOfWeek.SUNDAY ? 1 : dow.getValue() + 1;
    }

    private static int lastWeekdayOfMonth(int year, int month) {
        LocalDate last = LocalDate.of(year, month, 1).withDayOfMonth(LocalDate.of(year, month, 1).lengthOfMonth());
        DayOfWeek dow = last.getDayOfWeek();
        if (dow == DayOfWeek.SATURDAY) {
            return last.getDayOfMonth() - 1;
        }
        if (dow == DayOfWeek.SUNDAY) {
            return last.getDayOfMonth() - 2;
        }
        return last.getDayOfMonth();
    }

    private static int nearestWeekdayInMonth(int year, int month, int day) {
        LocalDate target = LocalDate.of(year, month, day);
        int len = target.lengthOfMonth();
        DayOfWeek dow = target.getDayOfWeek();
        if (dow == DayOfWeek.SATURDAY) {
            return (day == 1) ? 3 : day - 1;
        }
        if (dow == DayOfWeek.SUNDAY) {
            return (day == len) ? day - 2 : day + 1;
        }
        return day;
    }

    @FunctionalInterface
    private interface DomMatcher {
        boolean matches(LocalDate date);
    }

    @FunctionalInterface
    private interface DowMatcher {
        boolean matches(LocalDate date);
    }
}

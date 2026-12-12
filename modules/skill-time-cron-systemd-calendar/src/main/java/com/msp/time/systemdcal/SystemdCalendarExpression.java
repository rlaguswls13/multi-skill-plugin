package com.msp.time.systemdcal;

import java.time.DateTimeException;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Pure Java 21 systemd {@code OnCalendar} expression parser and next-execution calculator.
 *
 * <p>Supports standard systemd shorthands ({@code minutely}, {@code hourly}, {@code daily},
 * {@code weekly}, {@code monthly}, {@code quarterly}, {@code semiannually}, {@code yearly}/
 * {@code annually}), weekday filters ({@code Mon..Fri}, {@code Sat,Sun}, wrap-around {@code Fri..Mon}),
 * date patterns ({@code *-*-01}, {@code 2026-01..06-15}), time patterns ({@code 09:00:00},
 * {@code *:0/15}, {@code 09..17:00}), and optional trailing timezone (e.g. {@code UTC}, {@code Asia/Seoul}).
 */
public final class SystemdCalendarExpression {

    private static final int MIN_YEAR = 1970;
    private static final int MAX_YEAR = 2099;

    private static final Map<String, String> SHORTHANDS = Map.of(
            "minutely", "*-*-* *:*:00",
            "hourly", "*-*-* *:00:00",
            "daily", "*-*-* 00:00:00",
            "monthly", "*-*-01 00:00:00",
            "weekly", "Mon *-*-* 00:00:00",
            "yearly", "*-01-01 00:00:00",
            "annually", "*-01-01 00:00:00",
            "quarterly", "*-01,04,07,10-01 00:00:00",
            "semiannually", "*-01,07-01 00:00:00",
            "semi-annually", "*-01,07-01 00:00:00"
    );

    private static final Map<String, DayOfWeek> DAY_NAMES = Map.ofEntries(
            Map.entry("mon", DayOfWeek.MONDAY), Map.entry("monday", DayOfWeek.MONDAY),
            Map.entry("tue", DayOfWeek.TUESDAY), Map.entry("tuesday", DayOfWeek.TUESDAY),
            Map.entry("wed", DayOfWeek.WEDNESDAY), Map.entry("wednesday", DayOfWeek.WEDNESDAY),
            Map.entry("thu", DayOfWeek.THURSDAY), Map.entry("thursday", DayOfWeek.THURSDAY),
            Map.entry("fri", DayOfWeek.FRIDAY), Map.entry("friday", DayOfWeek.FRIDAY),
            Map.entry("sat", DayOfWeek.SATURDAY), Map.entry("saturday", DayOfWeek.SATURDAY),
            Map.entry("sun", DayOfWeek.SUNDAY), Map.entry("sunday", DayOfWeek.SUNDAY)
    );

    private final String expression;
    private final Set<DayOfWeek> daysOfWeek;
    private final BitSet years;
    private final int maxYear;
    private final BitSet months;
    private final BitSet days;
    private final BitSet hours;
    private final BitSet minutes;
    private final BitSet seconds;
    private final ZoneId explicitZone;

    private SystemdCalendarExpression(
            String expression,
            Set<DayOfWeek> daysOfWeek,
            BitSet years,
            int maxYear,
            BitSet months,
            BitSet days,
            BitSet hours,
            BitSet minutes,
            BitSet seconds,
            ZoneId explicitZone
    ) {
        this.expression = expression;
        this.daysOfWeek = daysOfWeek;
        this.years = years;
        this.maxYear = maxYear;
        this.months = months;
        this.days = days;
        this.hours = hours;
        this.minutes = minutes;
        this.seconds = seconds;
        this.explicitZone = explicitZone;
    }

    /**
     * Parses a systemd {@code OnCalendar} expression.
     *
     * @throws IllegalArgumentException if the expression is null, blank, or invalid
     */
    public static SystemdCalendarExpression parse(String expression) {
        if (expression == null || expression.isBlank()) {
            throw new IllegalArgumentException("systemd OnCalendar expression must not be null or blank");
        }
        String trimmed = expression.trim();
        String normalized = SHORTHANDS.getOrDefault(trimmed.toLowerCase(Locale.ROOT), trimmed);

        String[] rawTokens = normalized.split("\\s+");
        List<String> tokens = new ArrayList<>(List.of(rawTokens));

        ZoneId explicitZone = null;
        if (tokens.size() >= 2) {
            String last = tokens.get(tokens.size() - 1);
            if (!last.contains(":") && !last.contains("-") && !looksLikeWeekdaySpec(last)) {
                explicitZone = tryParseZone(last);
                if (explicitZone != null) {
                    tokens.remove(tokens.size() - 1);
                }
            }
        }

        if (tokens.isEmpty() || tokens.size() > 3) {
            throw new IllegalArgumentException("Invalid systemd OnCalendar expression: " + trimmed);
        }

        String dowToken = null;
        String dateToken = null;
        String timeToken = null;

        for (String token : tokens) {
            if (token.contains(":")) {
                if (timeToken != null) {
                    throw new IllegalArgumentException("Duplicate time component in OnCalendar: " + trimmed);
                }
                timeToken = token;
            } else if (token.contains("-")) {
                if (dateToken != null) {
                    throw new IllegalArgumentException("Duplicate date component in OnCalendar: " + trimmed);
                }
                dateToken = token;
            } else {
                if (dowToken != null) {
                    throw new IllegalArgumentException("Unexpected token '" + token + "' in OnCalendar: " + trimmed);
                }
                dowToken = token;
            }
        }

        Set<DayOfWeek> daysOfWeek = dowToken != null
                ? parseDayOfWeekSpec(dowToken)
                : EnumSet.allOf(DayOfWeek.class);

        String effectiveDate = dateToken != null ? dateToken : "*-*-*";
        String effectiveTime = timeToken != null ? timeToken : "00:00:00";

        String[] dateParts = effectiveDate.split("-", -1);
        if (dateParts.length != 3) {
            throw new IllegalArgumentException("Date component must be YYYY-MM-DD: " + effectiveDate);
        }
        BitSet years = parseComponent(dateParts[0], MIN_YEAR, MAX_YEAR, "year");
        BitSet months = parseComponent(dateParts[1], 1, 12, "month");
        BitSet days = parseComponent(dateParts[2], 1, 31, "day");

        int maxYear = years.previousSetBit(MAX_YEAR);
        if (maxYear < MIN_YEAR) {
            throw new IllegalArgumentException("Year component matches no valid years: " + dateParts[0]);
        }

        String[] timeParts = effectiveTime.split(":", -1);
        if (timeParts.length != 2 && timeParts.length != 3) {
            throw new IllegalArgumentException("Time component must be HH:MM or HH:MM:SS: " + effectiveTime);
        }
        BitSet hours = parseComponent(timeParts[0], 0, 23, "hour");
        BitSet minutes = parseComponent(timeParts[1], 0, 59, "minute");
        BitSet seconds = timeParts.length == 3
                ? parseComponent(timeParts[2], 0, 59, "second")
                : singleBit(0, 59);

        return new SystemdCalendarExpression(
                trimmed, daysOfWeek, years, maxYear, months, days, hours, minutes, seconds, explicitZone);
    }

    /**
     * Returns {@code true} if the expression is a valid systemd {@code OnCalendar} specification.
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

    public Optional<ZoneId> explicitZone() {
        return Optional.ofNullable(explicitZone);
    }

    /**
     * Returns {@code true} if {@code dateTime} matches this calendar expression.
     */
    public boolean matches(ZonedDateTime dateTime) {
        Objects.requireNonNull(dateTime, "dateTime must not be null");
        ZonedDateTime zoned = explicitZone != null ? dateTime.withZoneSameInstant(explicitZone) : dateTime;
        int year = zoned.getYear();
        if (year < MIN_YEAR || year > MAX_YEAR || !years.get(year)) {
            return false;
        }
        return months.get(zoned.getMonthValue())
                && days.get(zoned.getDayOfMonth())
                && daysOfWeek.contains(zoned.getDayOfWeek())
                && hours.get(zoned.getHour())
                && minutes.get(zoned.getMinute())
                && seconds.get(zoned.getSecond());
    }

    /**
     * Calculates the next execution strictly after {@code after}.
     * If the expression specifies an explicit timezone, the result is evaluated and returned in that zone.
     */
    public Optional<ZonedDateTime> nextExecution(ZonedDateTime after) {
        Objects.requireNonNull(after, "after must not be null");
        ZoneId zone = explicitZone != null ? explicitZone : after.getZone();
        ZonedDateTime base = explicitZone != null ? after.withZoneSameInstant(explicitZone) : after;
        ZonedDateTime candidate = base.truncatedTo(ChronoUnit.SECONDS).plusSeconds(1);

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
            if (!days.get(date.getDayOfMonth()) || !daysOfWeek.contains(date.getDayOfWeek())) {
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

            if (candidate.isAfter(base)) {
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

    // --- Component parsers ---

    private static boolean looksLikeWeekdaySpec(String token) {
        String lower = token.toLowerCase(Locale.ROOT);
        for (String part : lower.split(",", -1)) {
            if (part.contains("..")) {
                String[] bounds = part.split("\\.\\.", -1);
                if (bounds.length == 2 && DAY_NAMES.containsKey(bounds[0]) && DAY_NAMES.containsKey(bounds[1])) {
                    return true;
                }
            } else if (DAY_NAMES.containsKey(part)) {
                return true;
            }
        }
        return false;
    }

    private static ZoneId tryParseZone(String token) {
        try {
            return ZoneId.of(token);
        } catch (DateTimeException ex) {
            return null;
        }
    }

    private static Set<DayOfWeek> parseDayOfWeekSpec(String raw) {
        EnumSet<DayOfWeek> set = EnumSet.noneOf(DayOfWeek.class);
        for (String segment : raw.split(",", -1)) {
            if (segment.isEmpty()) {
                throw new IllegalArgumentException("Empty weekday segment in: " + raw);
            }
            if (segment.contains("..")) {
                String[] bounds = segment.split("\\.\\.", -1);
                if (bounds.length != 2) {
                    throw new IllegalArgumentException("Invalid weekday range: " + segment);
                }
                DayOfWeek start = parseDayName(bounds[0]);
                DayOfWeek end = parseDayName(bounds[1]);
                DayOfWeek cur = start;
                while (true) {
                    set.add(cur);
                    if (cur == end) {
                        break;
                    }
                    cur = cur.plus(1);
                }
            } else {
                set.add(parseDayName(segment));
            }
        }
        return set;
    }

    private static DayOfWeek parseDayName(String token) {
        DayOfWeek dow = DAY_NAMES.get(token.toLowerCase(Locale.ROOT));
        if (dow == null) {
            throw new IllegalArgumentException("Unknown weekday name: " + token);
        }
        return dow;
    }

    private static BitSet parseComponent(String raw, int min, int max, String fieldName) {
        BitSet bits = new BitSet(max + 1);
        for (String segment : raw.split(",", -1)) {
            if (segment.isEmpty()) {
                throw new IllegalArgumentException("Empty segment in " + fieldName + ": " + raw);
            }
            int step = 1;
            String base = segment;
            int slashIdx = segment.indexOf('/');
            if (slashIdx >= 0) {
                if (segment.indexOf('/', slashIdx + 1) >= 0) {
                    throw new IllegalArgumentException("Multiple '/' in " + fieldName + ": " + raw);
                }
                base = segment.substring(0, slashIdx);
                step = parseInt(segment.substring(slashIdx + 1), fieldName + " step");
                if (step <= 0) {
                    throw new IllegalArgumentException(fieldName + " step must be > 0: " + segment);
                }
            }

            int start;
            int end;
            if ("*".equals(base)) {
                start = min;
                end = max;
            } else if (base.contains("..")) {
                String[] bounds = base.split("\\.\\.", -1);
                if (bounds.length != 2) {
                    throw new IllegalArgumentException("Invalid range in " + fieldName + ": " + segment);
                }
                start = parseBoundedInt(bounds[0], min, max, fieldName);
                end = parseBoundedInt(bounds[1], min, max, fieldName);
                if (start > end) {
                    throw new IllegalArgumentException("Range start > end in " + fieldName + ": " + segment);
                }
            } else {
                start = parseBoundedInt(base, min, max, fieldName);
                end = (slashIdx >= 0) ? max : start;
            }

            for (int v = start; v <= end; v += step) {
                bits.set(v);
            }
        }
        return bits;
    }

    private static BitSet singleBit(int value, int max) {
        BitSet bs = new BitSet(max + 1);
        bs.set(value);
        return bs;
    }

    private static int parseBoundedInt(String token, int min, int max, String fieldName) {
        int val = parseInt(token, fieldName);
        if (val < min || val > max) {
            throw new IllegalArgumentException(fieldName + " out of range [" + min + ".." + max + "]: " + token);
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
}

package com.msp.time.rrule;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * Immutable RFC 5545 {@code RRULE} model supporting {@code FREQ}, {@code INTERVAL}, {@code COUNT},
 * {@code UNTIL}, {@code BYDAY}, {@code BYMONTHDAY}, {@code BYMONTH}, and {@code WKST}.
 */
public record RRule(
        RRuleFrequency frequency,
        int interval,
        Integer count,
        ZonedDateTime until,
        List<ByDayRule> byDay,
        List<Integer> byMonthDay,
        List<Integer> byMonth,
        DayOfWeek weekStart
) {
    private static final DateTimeFormatter BASIC_DATE = DateTimeFormatter.ofPattern("yyyyMMdd", Locale.ROOT);
    private static final DateTimeFormatter BASIC_LOCAL_DT = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss", Locale.ROOT);
    private static final DateTimeFormatter BASIC_UTC_DT = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'", Locale.ROOT);

    public RRule {
        Objects.requireNonNull(frequency, "frequency must not be null");
        if (interval < 1) {
            throw new IllegalArgumentException("interval must be >= 1");
        }
        if (count != null && count < 1) {
            throw new IllegalArgumentException("count must be >= 1");
        }
        if (count != null && until != null) {
            throw new IllegalArgumentException("RFC 5545 forbids specifying both COUNT and UNTIL in the same RRULE");
        }
        byDay = byDay == null ? List.of() : List.copyOf(byDay);
        byMonthDay = byMonthDay == null ? List.of() : List.copyOf(byMonthDay);
        for (int dom : byMonthDay) {
            if (dom == 0 || dom < -31 || dom > 31) {
                throw new IllegalArgumentException("BYMONTHDAY must be in [-31..-1] or [1..31], got: " + dom);
            }
        }
        byMonth = byMonth == null ? List.of() : List.copyOf(byMonth);
        for (int m : byMonth) {
            if (m < 1 || m > 12) {
                throw new IllegalArgumentException("BYMONTH must be in [1..12], got: " + m);
            }
        }
        weekStart = weekStart == null ? DayOfWeek.MONDAY : weekStart;
    }

    public static RRule parse(String expression) {
        Objects.requireNonNull(expression, "expression must not be null");
        String trimmed = expression.trim();
        if (trimmed.toUpperCase(Locale.ROOT).startsWith("RRULE:")) {
            trimmed = trimmed.substring("RRULE:".length()).trim();
        }
        if (trimmed.isEmpty()) {
            throw new IllegalArgumentException("RRULE expression must not be blank");
        }

        RRuleFrequency freq = null;
        int interval = 1;
        Integer count = null;
        ZonedDateTime until = null;
        List<ByDayRule> byDay = new ArrayList<>();
        List<Integer> byMonthDay = new ArrayList<>();
        List<Integer> byMonth = new ArrayList<>();
        DayOfWeek wkst = DayOfWeek.MONDAY;

        for (String part : trimmed.split(";")) {
            if (part.isBlank()) {
                continue;
            }
            int eq = part.indexOf('=');
            if (eq <= 0 || eq == part.length() - 1) {
                throw new IllegalArgumentException("Malformed RRULE part: " + part);
            }
            String key = part.substring(0, eq).trim().toUpperCase(Locale.ROOT);
            String val = part.substring(eq + 1).trim();
            switch (key) {
                case "FREQ" -> freq = RRuleFrequency.valueOf(val.toUpperCase(Locale.ROOT));
                case "INTERVAL" -> interval = Integer.parseInt(val);
                case "COUNT" -> count = Integer.parseInt(val);
                case "UNTIL" -> until = parseUntil(val);
                case "BYDAY" -> {
                    for (String tok : val.split(",")) {
                        byDay.add(ByDayRule.parse(tok));
                    }
                }
                case "BYMONTHDAY" -> {
                    for (String tok : val.split(",")) {
                        byMonthDay.add(Integer.parseInt(tok.trim()));
                    }
                }
                case "BYMONTH" -> {
                    for (String tok : val.split(",")) {
                        byMonth.add(Integer.parseInt(tok.trim()));
                    }
                }
                case "WKST" -> wkst = ByDayRule.parseDayCode(val);
                default -> throw new IllegalArgumentException("Unsupported RRULE parameter: " + key);
            }
        }

        if (freq == null) {
            throw new IllegalArgumentException("RRULE must contain FREQ");
        }
        return new RRule(freq, interval, count, until, byDay, byMonthDay, byMonth, wkst);
    }

    public String toRRuleString() {
        List<String> parts = new ArrayList<>();
        parts.add("FREQ=" + frequency.name());
        if (interval > 1) {
            parts.add("INTERVAL=" + interval);
        }
        if (count != null) {
            parts.add("COUNT=" + count);
        }
        if (until != null) {
            parts.add("UNTIL=" + BASIC_UTC_DT.format(until.withZoneSameInstant(ZoneOffset.UTC)));
        }
        if (!byMonth.isEmpty()) {
            parts.add("BYMONTH=" + byMonth.stream().map(String::valueOf).collect(Collectors.joining(",")));
        }
        if (!byMonthDay.isEmpty()) {
            parts.add("BYMONTHDAY=" + byMonthDay.stream().map(String::valueOf).collect(Collectors.joining(",")));
        }
        if (!byDay.isEmpty()) {
            parts.add("BYDAY=" + byDay.stream().map(ByDayRule::toRRuleToken).collect(Collectors.joining(",")));
        }
        if (weekStart != DayOfWeek.MONDAY) {
            parts.add("WKST=" + ByDayRule.toDayCode(weekStart));
        }
        return String.join(";", parts);
    }

    private static ZonedDateTime parseUntil(String val) {
        String s = val.trim().toUpperCase(Locale.ROOT);
        if (s.endsWith("Z")) {
            LocalDateTime ldt = LocalDateTime.parse(s.substring(0, s.length() - 1), BASIC_LOCAL_DT);
            return ldt.atZone(ZoneOffset.UTC);
        }
        if (s.length() == 8) {
            LocalDate d = LocalDate.parse(s, BASIC_DATE);
            return ZonedDateTime.of(d, LocalTime.of(23, 59, 59), ZoneOffset.UTC);
        }
        LocalDateTime ldt = LocalDateTime.parse(s, BASIC_LOCAL_DT);
        return ldt.atZone(ZoneOffset.UTC);
    }
}

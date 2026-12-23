package com.msp.time.relexpr;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Parses relative date expressions (today, +7d, -2w, next monday, end of month, start of year).
 */
public final class RelativeDateExpressionParser {

    private static final Pattern OFFSET = Pattern.compile("^([+-]?\\d+)([dwmy])$");
    private static final Pattern NEXT_PREV_DOW = Pattern.compile("^(next|last)\\s+(monday|tuesday|wednesday|thursday|friday|saturday|sunday)$");

    private RelativeDateExpressionParser() {
    }

    public static LocalDate resolve(String expression, LocalDate baseDate) {
        Objects.requireNonNull(expression, "expression must not be null");
        Objects.requireNonNull(baseDate, "baseDate must not be null");
        String norm = expression.trim().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
        return switch (norm) {
            case "today", "now" -> baseDate;
            case "tomorrow" -> baseDate.plusDays(1);
            case "yesterday" -> baseDate.minusDays(1);
            case "start of month" -> baseDate.withDayOfMonth(1);
            case "end of month" -> baseDate.with(TemporalAdjusters.lastDayOfMonth());
            case "start of year" -> baseDate.withDayOfYear(1);
            case "end of year" -> baseDate.with(TemporalAdjusters.lastDayOfYear());
            default -> parsePattern(norm, baseDate);
        };
    }

    private static LocalDate parsePattern(String norm, LocalDate base) {
        Matcher om = OFFSET.matcher(norm);
        if (om.matches()) {
            long amount = Long.parseLong(om.group(1));
            return switch (om.group(2)) {
                case "d" -> base.plusDays(amount);
                case "w" -> base.plusWeeks(amount);
                case "m" -> base.plusMonths(amount);
                case "y" -> base.plusYears(amount);
                default -> throw new IllegalArgumentException("Unsupported unit: " + norm);
            };
        }
        Matcher dm = NEXT_PREV_DOW.matcher(norm);
        if (dm.matches()) {
            DayOfWeek dow = DayOfWeek.valueOf(dm.group(2).toUpperCase(Locale.ROOT));
            return "next".equals(dm.group(1))
                    ? base.with(TemporalAdjusters.next(dow))
                    : base.with(TemporalAdjusters.previous(dow));
        }
        throw new IllegalArgumentException("Unsupported relative date expression: " + norm);
    }
}

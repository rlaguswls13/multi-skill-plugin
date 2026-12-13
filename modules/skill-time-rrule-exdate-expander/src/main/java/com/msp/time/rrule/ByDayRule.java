package com.msp.time.rrule;

import java.time.DayOfWeek;
import java.util.Locale;
import java.util.Objects;

/**
 * Represents a single RFC 5545 {@code BYDAY} entry such as {@code MO}, {@code 2TU}, or {@code -1FR}.
 */
public record ByDayRule(Integer ordinal, DayOfWeek dayOfWeek) {

    public ByDayRule {
        Objects.requireNonNull(dayOfWeek, "dayOfWeek must not be null");
        if (ordinal != null && (ordinal == 0 || ordinal < -53 || ordinal > 53)) {
            throw new IllegalArgumentException("BYDAY ordinal must be in [-53..-1] or [1..53], got: " + ordinal);
        }
    }

    public static ByDayRule of(DayOfWeek dayOfWeek) {
        return new ByDayRule(null, dayOfWeek);
    }

    public static ByDayRule of(int ordinal, DayOfWeek dayOfWeek) {
        return new ByDayRule(ordinal, dayOfWeek);
    }

    public static ByDayRule parse(String token) {
        Objects.requireNonNull(token, "BYDAY token must not be null");
        String t = token.trim().toUpperCase(Locale.ROOT);
        if (t.length() < 2) {
            throw new IllegalArgumentException("Invalid BYDAY token: " + token);
        }
        String dayPart = t.substring(t.length() - 2);
        String ordPart = t.substring(0, t.length() - 2);
        DayOfWeek dow = parseDayCode(dayPart);
        Integer ord = ordPart.isEmpty() ? null : Integer.parseInt(ordPart);
        return new ByDayRule(ord, dow);
    }

    public String toRRuleToken() {
        String code = toDayCode(dayOfWeek);
        return ordinal == null ? code : ordinal + code;
    }

    public static DayOfWeek parseDayCode(String code) {
        return switch (code.toUpperCase(Locale.ROOT)) {
            case "MO" -> DayOfWeek.MONDAY;
            case "TU" -> DayOfWeek.TUESDAY;
            case "WE" -> DayOfWeek.WEDNESDAY;
            case "TH" -> DayOfWeek.THURSDAY;
            case "FR" -> DayOfWeek.FRIDAY;
            case "SA" -> DayOfWeek.SATURDAY;
            case "SU" -> DayOfWeek.SUNDAY;
            default -> throw new IllegalArgumentException("Unknown RFC 5545 weekday code: " + code);
        };
    }

    public static String toDayCode(DayOfWeek dow) {
        return switch (dow) {
            case MONDAY -> "MO";
            case TUESDAY -> "TU";
            case WEDNESDAY -> "WE";
            case THURSDAY -> "TH";
            case FRIDAY -> "FR";
            case SATURDAY -> "SA";
            case SUNDAY -> "SU";
        };
    }
}

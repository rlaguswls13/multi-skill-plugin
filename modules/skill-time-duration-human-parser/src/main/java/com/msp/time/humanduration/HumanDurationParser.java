package com.msp.time.humanduration;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Parses and formats human-readable durations such as {@code 2h30m}, {@code 1d 4h 15s},
 * {@code 500ms}, {@code 3w2d}, {@code 1.5h}, and ISO-8601 strings like {@code PT15M}.
 */
public final class HumanDurationParser {

    private static final BigDecimal NS_PER_US = BigDecimal.valueOf(1_000L);
    private static final BigDecimal NS_PER_MS = BigDecimal.valueOf(1_000_000L);
    private static final BigDecimal NS_PER_S = BigDecimal.valueOf(1_000_000_000L);
    private static final BigDecimal NS_PER_M = NS_PER_S.multiply(BigDecimal.valueOf(60L));
    private static final BigDecimal NS_PER_H = NS_PER_M.multiply(BigDecimal.valueOf(60L));
    private static final BigDecimal NS_PER_D = NS_PER_H.multiply(BigDecimal.valueOf(24L));
    private static final BigDecimal NS_PER_W = NS_PER_D.multiply(BigDecimal.valueOf(7L));

    private static final Pattern TOKEN_PATTERN = Pattern.compile("(\\d+(?:\\.\\d+)?)\\s*([a-zA-Zµμ]+)");

    private HumanDurationParser() {
    }

    /**
     * Parses a human-readable duration or ISO-8601 duration string into a {@link Duration}.
     *
     * @throws IllegalArgumentException if input is null, blank, malformed, or overflows
     */
    public static Duration parse(String input) {
        if (input == null || input.isBlank()) {
            throw new IllegalArgumentException("Duration input must not be null or blank");
        }
        String trimmed = input.trim();

        // Support ISO-8601 durations (e.g. PT15M, -PT30S, P2DT3H)
        String upper = trimmed.toUpperCase(Locale.ROOT);
        if (upper.startsWith("P") || upper.startsWith("+P") || upper.startsWith("-P")) {
            try {
                return Duration.parse(upper);
            } catch (DateTimeParseException e) {
                throw new IllegalArgumentException("Invalid ISO-8601 duration: " + input, e);
            }
        }

        boolean negative = false;
        String body = trimmed;
        if (body.startsWith("-")) {
            negative = true;
            body = body.substring(1).trim();
        } else if (body.startsWith("+")) {
            body = body.substring(1).trim();
        }
        if (body.isEmpty()) {
            throw new IllegalArgumentException("Duration input has no value: " + input);
        }

        Matcher matcher = TOKEN_PATTERN.matcher(body);
        int cursor = 0;
        int tokenCount = 0;
        BigDecimal totalNanos = BigDecimal.ZERO;

        while (matcher.find()) {
            String between = body.substring(cursor, matcher.start());
            if (!between.matches("[\\s,]*")) {
                throw new IllegalArgumentException("Unexpected characters '" + between + "' in duration: " + input);
            }
            BigDecimal amount = new BigDecimal(matcher.group(1));
            String unit = matcher.group(2).toLowerCase(Locale.ROOT);
            BigDecimal multiplier = unitToNanos(unit);
            if (multiplier == null) {
                throw new IllegalArgumentException("Unknown duration unit '" + matcher.group(2) + "' in: " + input);
            }
            totalNanos = totalNanos.add(amount.multiply(multiplier));
            cursor = matcher.end();
            tokenCount++;
        }

        if (tokenCount == 0 || !body.substring(cursor).isBlank()) {
            throw new IllegalArgumentException("Invalid duration format: " + input);
        }

        BigDecimal roundedNanos = totalNanos.setScale(0, RoundingMode.HALF_UP);
        BigDecimal[] divRem = roundedNanos.divideAndRemainder(NS_PER_S);
        long seconds;
        long nanos;
        try {
            seconds = divRem[0].longValueExact();
            nanos = divRem[1].longValueExact();
        } catch (ArithmeticException e) {
            throw new IllegalArgumentException("Duration overflows java.time.Duration: " + input, e);
        }

        Duration result = Duration.ofSeconds(seconds, nanos);
        return negative ? result.negated() : result;
    }

    /**
     * Attempts to parse the input string, returning {@link Optional#empty()} if invalid.
     */
    public static Optional<Duration> tryParse(String input) {
        try {
            return Optional.of(parse(input));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    public static String formatCompact(Duration duration) {
        return format(duration, DurationFormatStyle.COMPACT);
    }

    public static String formatVerbose(Duration duration) {
        return format(duration, DurationFormatStyle.VERBOSE);
    }

    public static String format(Duration duration, DurationFormatStyle style) {
        Objects.requireNonNull(duration, "duration must not be null");
        Objects.requireNonNull(style, "style must not be null");

        if (style == DurationFormatStyle.ISO_8601) {
            return duration.toString();
        }
        if (duration.isZero()) {
            return style == DurationFormatStyle.VERBOSE ? "0 seconds" : "0s";
        }

        boolean negative = duration.isNegative();
        Duration abs = duration.abs();

        long totalSeconds = abs.getSeconds();
        long days = totalSeconds / 86_400;
        long remSeconds = totalSeconds % 86_400;
        long hours = remSeconds / 3_600;
        remSeconds %= 3_600;
        long minutes = remSeconds / 60;
        long seconds = remSeconds % 60;

        int nanoPart = abs.getNano();
        int millis = nanoPart / 1_000_000;
        int remNanos = nanoPart % 1_000_000;
        int micros = remNanos / 1_000;
        int nanos = remNanos % 1_000;

        List<String> parts = new ArrayList<>();
        appendUnit(parts, days, "d", "day", "days", style);
        appendUnit(parts, hours, "h", "hour", "hours", style);
        appendUnit(parts, minutes, "m", "minute", "minutes", style);
        appendUnit(parts, seconds, "s", "second", "seconds", style);
        appendUnit(parts, millis, "ms", "millisecond", "milliseconds", style);
        appendUnit(parts, micros, "us", "microsecond", "microseconds", style);
        appendUnit(parts, nanos, "ns", "nanosecond", "nanoseconds", style);

        String delimiter = style == DurationFormatStyle.COMPACT ? "" : " ";
        String joined = String.join(delimiter, parts);
        return negative ? "-" + joined : joined;
    }

    private static void appendUnit(
            List<String> parts,
            long value,
            String shortLabel,
            String singular,
            String plural,
            DurationFormatStyle style
    ) {
        if (value == 0) {
            return;
        }
        if (style == DurationFormatStyle.VERBOSE) {
            parts.add(value + " " + (value == 1 ? singular : plural));
        } else {
            parts.add(value + shortLabel);
        }
    }

    private static BigDecimal unitToNanos(String unit) {
        return switch (unit) {
            case "w", "wk", "wks", "week", "weeks" -> NS_PER_W;
            case "d", "day", "days" -> NS_PER_D;
            case "h", "hr", "hrs", "hour", "hours" -> NS_PER_H;
            case "m", "min", "mins", "minute", "minutes" -> NS_PER_M;
            case "s", "sec", "secs", "second", "seconds" -> NS_PER_S;
            case "ms", "msec", "msecs", "millisecond", "milliseconds" -> NS_PER_MS;
            case "us", "µs", "μs", "usec", "usecs", "microsecond", "microseconds" -> NS_PER_US;
            case "ns", "nsec", "nsecs", "nanosecond", "nanoseconds" -> BigDecimal.ONE;
            default -> null;
        };
    }
}

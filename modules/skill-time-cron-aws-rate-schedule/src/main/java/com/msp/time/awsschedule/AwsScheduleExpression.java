package com.msp.time.awsschedule;

import java.time.DayOfWeek;
import java.time.Duration;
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
 * Pure Java 21 AWS EventBridge {@code rate(...)} and 6-field {@code cron(...)} expression
 * parser, validator, and next-N execution calculator.
 *
 * <p>Supported formats:
 * <ul>
 *   <li>{@code rate(value unit)} — e.g. {@code rate(1 minute)}, {@code rate(5 minutes)},
 *       {@code rate(1 hour)}, {@code rate(2 hours)}, {@code rate(1 day)}, {@code rate(7 days)}.
 *       Enforces AWS singular/plural unit rules.</li>
 *   <li>{@code cron(minutes hours day-of-month month day-of-week year)} — 6 fields with
 *       {@code *}, {@code ,}, {@code -}, {@code /}, {@code ?}, {@code L}, {@code W}, {@code #}.</li>
 * </ul>
 */
public final class AwsScheduleExpression {

    private static final int MIN_YEAR = 1970;
    private static final int MAX_YEAR = 2199;

    private static final Map<String, Integer> MONTH_NAMES = Map.ofEntries(
            Map.entry("JAN", 1), Map.entry("FEB", 2), Map.entry("MAR", 3), Map.entry("APR", 4),
            Map.entry("MAY", 5), Map.entry("JUN", 6), Map.entry("JUL", 7), Map.entry("AUG", 8),
            Map.entry("SEP", 9), Map.entry("OCT", 10), Map.entry("NOV", 11), Map.entry("DEC", 12)
    );

    private static final Map<String, Integer> DOW_NAMES = Map.of(
            "SUN", 1, "MON", 2, "TUE", 3, "WED", 4, "THU", 5, "FRI", 6, "SAT", 7
    );

    private final String expression;
    private final AwsScheduleType type;
    private final Duration rateDuration;
    private final AwsCronSpec cronSpec;

    private AwsScheduleExpression(
            String expression,
            AwsScheduleType type,
            Duration rateDuration,
            AwsCronSpec cronSpec
    ) {
        this.expression = expression;
        this.type = type;
        this.rateDuration = rateDuration;
        this.cronSpec = cronSpec;
    }

    /**
     * Parses an AWS EventBridge {@code rate(...)} or {@code cron(...)} expression.
     *
     * @throws IllegalArgumentException if the expression violates AWS EventBridge syntax rules
     */
    public static AwsScheduleExpression parse(String expression) {
        if (expression == null || expression.isBlank()) {
            throw new IllegalArgumentException("AWS schedule expression must not be null or blank");
        }
        String trimmed = expression.trim();
        if (trimmed.startsWith("rate(") && trimmed.endsWith(")")) {
            String inner = trimmed.substring(5, trimmed.length() - 1).trim();
            Duration duration = parseRateInner(inner, trimmed);
            return new AwsScheduleExpression(trimmed, AwsScheduleType.RATE, duration, null);
        }
        if (trimmed.startsWith("cron(") && trimmed.endsWith(")")) {
            String inner = trimmed.substring(5, trimmed.length() - 1).trim();
            AwsCronSpec spec = parseCronInner(inner, trimmed);
            return new AwsScheduleExpression(trimmed, AwsScheduleType.CRON, null, spec);
        }
        throw new IllegalArgumentException(
                "AWS schedule expression must be wrapped in rate(...) or cron(...): " + trimmed);
    }

    /**
     * Returns {@code true} if the expression is valid per AWS EventBridge rules.
     */
    public static boolean isValid(String expression) {
        return validate(expression).valid();
    }

    /**
     * Validates an AWS EventBridge expression and returns a structured {@link ValidationResult}.
     */
    public static ValidationResult validate(String expression) {
        try {
            parse(expression);
            return ValidationResult.ok();
        } catch (IllegalArgumentException ex) {
            return ValidationResult.error(ex.getMessage());
        }
    }

    public AwsScheduleType type() {
        return type;
    }

    public String expression() {
        return expression;
    }

    public Optional<Duration> rateDuration() {
        return Optional.ofNullable(rateDuration);
    }

    /**
     * Calculates the next execution strictly after {@code after}.
     */
    public Optional<ZonedDateTime> nextExecution(ZonedDateTime after) {
        Objects.requireNonNull(after, "after must not be null");
        if (type == AwsScheduleType.RATE) {
            return Optional.of(after.plus(rateDuration));
        }
        return cronSpec.nextExecution(after);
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

    // --- rate(...) parser ---

    private static Duration parseRateInner(String inner, String fullExpr) {
        String[] parts = inner.split("\\s+");
        if (parts.length != 2) {
            throw new IllegalArgumentException("rate() must have exactly '<value> <unit>': " + fullExpr);
        }
        long value;
        try {
            value = Long.parseLong(parts[0]);
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("Invalid rate value: " + parts[0], ex);
        }
        if (value <= 0) {
            throw new IllegalArgumentException("Rate value must be a positive integer (> 0): " + fullExpr);
        }
        String unit = parts[1];
        if (value == 1) {
            return switch (unit) {
                case "minute" -> Duration.ofMinutes(1);
                case "hour" -> Duration.ofHours(1);
                case "day" -> Duration.ofDays(1);
                case "minutes", "hours", "days" -> throw new IllegalArgumentException(
                        "AWS rate(1 ...) requires singular unit (minute, hour, day), got: " + unit);
                default -> throw new IllegalArgumentException("Unsupported rate unit: " + unit);
            };
        } else {
            return switch (unit) {
                case "minutes" -> Duration.ofMinutes(value);
                case "hours" -> Duration.ofHours(value);
                case "days" -> Duration.ofDays(value);
                case "minute", "hour", "day" -> throw new IllegalArgumentException(
                        "AWS rate(" + value + " ...) requires plural unit (minutes, hours, days), got: " + unit);
                default -> throw new IllegalArgumentException("Unsupported rate unit: " + unit);
            };
        }
    }

    // --- cron(...) 6-field AWS EventBridge parser ---

    private static AwsCronSpec parseCronInner(String inner, String fullExpr) {
        String[] parts = inner.split("\\s+");
        if (parts.length != 6) {
            throw new IllegalArgumentException(
                    "AWS EventBridge cron() must have exactly 6 fields (min hour dom month dow year), got "
                            + parts.length + ": " + fullExpr);
        }

        BitSet minutes = parseNumericField(parts[0], 0, 59, Map.of(), "minute");
        BitSet hours = parseNumericField(parts[1], 0, 23, Map.of(), "hour");

        String domRaw = parts[2].toUpperCase(Locale.ROOT);
        String monthRaw = parts[3].toUpperCase(Locale.ROOT);
        String dowRaw = parts[4].toUpperCase(Locale.ROOT);
        String yearRaw = parts[5].toUpperCase(Locale.ROOT);

        boolean domQ = "?".equals(domRaw);
        boolean dowQ = "?".equals(dowRaw);
        if (domQ == dowQ) {
            throw new IllegalArgumentException(
                    "Exactly one of day-of-month or day-of-week must be '?' in AWS cron(): " + fullExpr);
        }

        DomMatcher domMatcher = parseDomField(domRaw);
        BitSet months = parseNumericField(monthRaw, 1, 12, MONTH_NAMES, "month");
        DowMatcher dowMatcher = parseDowField(dowRaw);
        BitSet years = parseNumericField(yearRaw, MIN_YEAR, MAX_YEAR, Map.of(), "year");

        int maxYear = years.previousSetBit(MAX_YEAR);
        if (maxYear < MIN_YEAR) {
            throw new IllegalArgumentException("Year field matches no valid years: " + yearRaw);
        }
        return new AwsCronSpec(minutes, hours, domMatcher, months, dowMatcher, years, maxYear);
    }

    private static BitSet parseNumericField(
            String raw, int min, int max, Map<String, Integer> aliases, String fieldName
    ) {
        String upper = raw.toUpperCase(Locale.ROOT);
        if (upper.contains("?")) {
            throw new IllegalArgumentException("'?' is not allowed in " + fieldName + " field: " + raw);
        }
        BitSet bits = new BitSet(max + 1);
        for (String segment : upper.split(",", -1)) {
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
                step = parsePositiveInt(segment.substring(slashIdx + 1), fieldName + " step");
            }
            int start;
            int end;
            if ("*".equals(base)) {
                start = min;
                end = max;
            } else if (base.contains("-")) {
                String[] range = base.split("-", -1);
                if (range.length != 2) {
                    throw new IllegalArgumentException("Invalid range in " + fieldName + ": " + segment);
                }
                start = parseTokenValue(range[0], min, max, aliases, fieldName);
                end = parseTokenValue(range[1], min, max, aliases, fieldName);
                if (start > end) {
                    throw new IllegalArgumentException("Range start > end in " + fieldName + ": " + segment);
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
            String token, int min, int max, Map<String, Integer> aliases, String fieldName
    ) {
        Integer aliased = aliases.get(token);
        int value = aliased != null ? aliased : parseInt(token, fieldName);
        if (value < min || value > max) {
            throw new IllegalArgumentException(
                    fieldName + " out of range [" + min + ".." + max + "]: " + token);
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
            return date -> {
                LocalDate last = date.withDayOfMonth(date.lengthOfMonth());
                int lw = switch (last.getDayOfWeek()) {
                    case SATURDAY -> last.getDayOfMonth() - 1;
                    case SUNDAY -> last.getDayOfMonth() - 2;
                    default -> last.getDayOfMonth();
                };
                return date.getDayOfMonth() == lw;
            };
        }
        if (domRaw.endsWith("W")) {
            int day = parseInt(domRaw.substring(0, domRaw.length() - 1), "day-of-month W");
            if (day < 1 || day > 31) {
                throw new IllegalArgumentException("W day must be 1..31: " + domRaw);
            }
            return date -> {
                int len = date.lengthOfMonth();
                if (day > len) {
                    return false;
                }
                LocalDate target = LocalDate.of(date.getYear(), date.getMonthValue(), day);
                int resolved = switch (target.getDayOfWeek()) {
                    case SATURDAY -> (day == 1) ? 3 : day - 1;
                    case SUNDAY -> (day == len) ? day - 2 : day + 1;
                    default -> day;
                };
                return date.getDayOfMonth() == resolved;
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
            return date -> toAwsDow(date.getDayOfWeek()) == 7;
        }
        if (dowRaw.endsWith("L")) {
            int target = parseTokenValue(dowRaw.substring(0, dowRaw.length() - 1), 1, 7, DOW_NAMES, "day-of-week L");
            return date -> toAwsDow(date.getDayOfWeek()) == target
                    && date.plusDays(7).getMonthValue() != date.getMonthValue();
        }
        if (dowRaw.contains("#")) {
            String[] hashParts = dowRaw.split("#", -1);
            if (hashParts.length != 2) {
                throw new IllegalArgumentException("Invalid '#' syntax in day-of-week: " + dowRaw);
            }
            int target = parseTokenValue(hashParts[0], 1, 7, DOW_NAMES, "day-of-week #");
            int nth = parseInt(hashParts[1], "day-of-week #nth");
            if (nth < 1 || nth > 5) {
                throw new IllegalArgumentException("Nth weekday must be 1..5: " + dowRaw);
            }
            return date -> toAwsDow(date.getDayOfWeek()) == target
                    && ((date.getDayOfMonth() - 1) / 7 + 1) == nth;
        }
        BitSet dows = parseNumericField(dowRaw, 1, 7, DOW_NAMES, "day-of-week");
        return date -> dows.get(toAwsDow(date.getDayOfWeek()));
    }

    private static int toAwsDow(DayOfWeek dow) {
        return dow == DayOfWeek.SUNDAY ? 1 : dow.getValue() + 1;
    }

    @FunctionalInterface
    private interface DomMatcher {
        boolean matches(LocalDate date);
    }

    @FunctionalInterface
    private interface DowMatcher {
        boolean matches(LocalDate date);
    }

    private record AwsCronSpec(
            BitSet minutes,
            BitSet hours,
            DomMatcher domMatcher,
            BitSet months,
            DowMatcher dowMatcher,
            BitSet years,
            int maxYear
    ) {
        Optional<ZonedDateTime> nextExecution(ZonedDateTime after) {
            ZoneId zone = after.getZone();
            ZonedDateTime candidate = after.truncatedTo(ChronoUnit.MINUTES).plusMinutes(1);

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
                        candidate = ZonedDateTime.of(date, LocalTime.of(nextHour, 0), zone);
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
                            candidate = ZonedDateTime.of(date, LocalTime.of(nextHour, 0), zone);
                        }
                    } else {
                        candidate = ZonedDateTime.of(date, LocalTime.of(hour, nextMinute), zone);
                    }
                    continue;
                }

                if (candidate.isAfter(after)) {
                    return Optional.of(candidate);
                }
                candidate = candidate.plusMinutes(1);
            }
            return Optional.empty();
        }
    }
}

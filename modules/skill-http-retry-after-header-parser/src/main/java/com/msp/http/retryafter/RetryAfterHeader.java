package com.msp.http.retryafter;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoField;
import java.time.temporal.ChronoUnit;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalLong;

/**
 * RFC 9110 §10.2.3 {@code Retry-After} HTTP header parser, builder, and wait-duration calculator.
 *
 * <p>Supports both {@code delay-seconds} ({@code 120}) and {@code HTTP-date}
 * (IMF-fixdate {@code Wed, 21 Oct 2015 07:28:00 GMT}, plus obsolete RFC 850 and ANSI C asctime
 * formats when parsing per RFC 9110 §5.6.7).</p>
 */
public final class RetryAfterHeader {

    /** RFC 9110 §5.6.7 IMF-fixdate formatter (always GMT, US locale). */
    public static final DateTimeFormatter IMF_FIXDATE =
            DateTimeFormatter.ofPattern("EEE, dd MMM yyyy HH:mm:ss 'GMT'", Locale.US)
                    .withZone(ZoneOffset.UTC);

    private static final DateTimeFormatter RFC_850_FORMATTER = new DateTimeFormatterBuilder()
            .appendPattern("EEEE, dd-MMM-")
            .appendValueReduced(ChronoField.YEAR, 2, 2, 1970)
            .appendPattern(" HH:mm:ss 'GMT'")
            .toFormatter(Locale.US)
            .withZone(ZoneOffset.UTC);

    private static final DateTimeFormatter ASCTIME_DOUBLE_SPACE =
            DateTimeFormatter.ofPattern("EEE MMM  d HH:mm:ss yyyy", Locale.US);

    private static final DateTimeFormatter ASCTIME_SINGLE_SPACE =
            DateTimeFormatter.ofPattern("EEE MMM dd HH:mm:ss yyyy", Locale.US);

    private final RetryAfterFormat format;
    private final Long delaySeconds;
    private final Instant retryAt;

    private RetryAfterHeader(RetryAfterFormat format, Long delaySeconds, Instant retryAt) {
        this.format = Objects.requireNonNull(format, "format");
        this.delaySeconds = delaySeconds;
        this.retryAt = retryAt;
    }

    /** Creates a {@code Retry-After} header using non-negative delay-seconds. */
    public static RetryAfterHeader ofDelaySeconds(long seconds) {
        if (seconds < 0) {
            throw new IllegalArgumentException("delaySeconds must be >= 0, got: " + seconds);
        }
        return new RetryAfterHeader(RetryAfterFormat.DELAY_SECONDS, seconds, null);
    }

    /** Creates a {@code Retry-After} header from a non-negative {@link Duration} (truncated to whole seconds). */
    public static RetryAfterHeader ofDelay(Duration duration) {
        Objects.requireNonNull(duration, "duration");
        if (duration.isNegative()) {
            throw new IllegalArgumentException("duration must not be negative: " + duration);
        }
        return ofDelaySeconds(duration.toSeconds());
    }

    /** Creates a {@code Retry-After} header using an IMF-fixdate HTTP-date timestamp (truncated to seconds). */
    public static RetryAfterHeader ofHttpDate(Instant retryAt) {
        Objects.requireNonNull(retryAt, "retryAt");
        return new RetryAfterHeader(RetryAfterFormat.HTTP_DATE, null, retryAt.truncatedTo(ChronoUnit.SECONDS));
    }

    /**
     * Parses an RFC 9110 {@code Retry-After} header value (either delay-seconds or HTTP-date).
     *
     * @throws IllegalArgumentException if the header value is null, blank, contains CRLF, or is malformed
     */
    public static RetryAfterHeader parse(String headerValue) {
        if (headerValue == null) {
            throw new IllegalArgumentException("Retry-After header must not be null");
        }
        if (headerValue.indexOf('\r') >= 0 || headerValue.indexOf('\n') >= 0) {
            throw new IllegalArgumentException("Retry-After header must not contain CR/LF");
        }
        String trimmed = headerValue.trim();
        if (trimmed.isEmpty()) {
            throw new IllegalArgumentException("Retry-After header must not be blank");
        }

        if (isAsciiDigits(trimmed)) {
            try {
                long seconds = Long.parseLong(trimmed);
                return ofDelaySeconds(seconds);
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("Retry-After delay-seconds overflow: " + trimmed, e);
            }
        }

        Instant parsedDate = parseHttpDate(trimmed);
        return ofHttpDate(parsedDate);
    }

    /** Returns {@code true} if the header value is a syntactically valid RFC 9110 {@code Retry-After}. */
    public static boolean isValid(String headerValue) {
        try {
            parse(headerValue);
            return true;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    public RetryAfterFormat format() {
        return format;
    }

    public OptionalLong delaySeconds() {
        return delaySeconds != null ? OptionalLong.of(delaySeconds) : OptionalLong.empty();
    }

    public Optional<Instant> retryAt() {
        return Optional.ofNullable(retryAt);
    }

    /**
     * Computes the exact wait duration relative to the given {@link Clock}.
     * Past HTTP-date timestamps are clamped to {@link Duration#ZERO}.
     */
    public Duration computeWaitDuration(Clock clock) {
        Objects.requireNonNull(clock, "clock");
        return computeWaitDuration(clock.instant());
    }

    /**
     * Computes the exact wait duration relative to the given {@link Clock}, clamped to {@code [0, maxWait]}.
     */
    public Duration computeWaitDuration(Clock clock, Duration maxWait) {
        Objects.requireNonNull(clock, "clock");
        return computeWaitDuration(clock.instant(), maxWait);
    }

    /**
     * Computes the exact wait duration relative to {@code now}.
     * Past HTTP-date timestamps are clamped to {@link Duration#ZERO}.
     */
    public Duration computeWaitDuration(Instant now) {
        Objects.requireNonNull(now, "now");
        if (format == RetryAfterFormat.DELAY_SECONDS) {
            return Duration.ofSeconds(delaySeconds);
        }
        Duration diff = Duration.between(now, retryAt);
        return diff.isNegative() ? Duration.ZERO : diff;
    }

    /**
     * Computes the wait duration relative to {@code now}, clamped to {@code [0, maxWait]}.
     */
    public Duration computeWaitDuration(Instant now, Duration maxWait) {
        Objects.requireNonNull(maxWait, "maxWait");
        if (maxWait.isNegative()) {
            throw new IllegalArgumentException("maxWait must not be negative: " + maxWait);
        }
        Duration raw = computeWaitDuration(now);
        return raw.compareTo(maxWait) > 0 ? maxWait : raw;
    }

    /** Computes the next retry {@link Instant} using the provided {@link Clock}. */
    public Instant nextRetryInstant(Clock clock) {
        Objects.requireNonNull(clock, "clock");
        Instant now = clock.instant();
        return now.plus(computeWaitDuration(now));
    }

    /** Computes the next retry {@link Instant} clamped by {@code maxWait}. */
    public Instant nextRetryInstant(Clock clock, Duration maxWait) {
        Objects.requireNonNull(clock, "clock");
        Instant now = clock.instant();
        return now.plus(computeWaitDuration(now, maxWait));
    }

    /** Serializes this header to RFC 9110 wire format ({@code "120"} or IMF-fixdate GMT string). */
    public String toHeaderValue() {
        if (format == RetryAfterFormat.DELAY_SECONDS) {
            return Long.toString(delaySeconds);
        }
        return IMF_FIXDATE.format(retryAt);
    }

    private static boolean isAsciiDigits(String s) {
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c < '0' || c > '9') {
                return false;
            }
        }
        return !s.isEmpty();
    }

    private static Instant parseHttpDate(String text) {
        // 1. Preferred IMF-fixdate (RFC 9110 §5.6.7)
        try {
            return ZonedDateTime.parse(text, IMF_FIXDATE).toInstant();
        } catch (DateTimeParseException ignored) {
            // Try fallback formats
        }
        // 2. Standard RFC 1123 (accepts 1-digit day)
        try {
            return ZonedDateTime.parse(text, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant();
        } catch (DateTimeParseException ignored) {
            // Try fallback formats
        }
        // 3. Obsolete RFC 850
        try {
            return ZonedDateTime.parse(text, RFC_850_FORMATTER).toInstant();
        } catch (DateTimeParseException ignored) {
            // Try fallback formats
        }
        // 4. Obsolete ANSI C asctime()
        try {
            return LocalDateTime.parse(text, ASCTIME_SINGLE_SPACE).toInstant(ZoneOffset.UTC);
        } catch (DateTimeParseException ignored) {
            // Try double-space single-digit day
        }
        try {
            return LocalDateTime.parse(text, ASCTIME_DOUBLE_SPACE).toInstant(ZoneOffset.UTC);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Invalid RFC 9110 Retry-After value: " + text, e);
        }
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof RetryAfterHeader that)) return false;
        return format == that.format
                && Objects.equals(delaySeconds, that.delaySeconds)
                && Objects.equals(retryAt, that.retryAt);
    }

    @Override
    public int hashCode() {
        return Objects.hash(format, delaySeconds, retryAt);
    }

    @Override
    public String toString() {
        return "RetryAfterHeader{" + toHeaderValue() + '}';
    }
}

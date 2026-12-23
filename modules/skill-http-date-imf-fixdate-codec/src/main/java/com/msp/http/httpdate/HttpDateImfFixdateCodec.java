package com.msp.http.httpdate;

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoField;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Pure Java 21 RFC 9110 HTTP-date codec supporting IMF-fixdate, RFC 850, and ANSI C asctime.
 */
public final class HttpDateImfFixdateCodec {

    private static final DateTimeFormatter IMF_FIXDATE = DateTimeFormatter
            .ofPattern("EEE, dd MMM yyyy HH:mm:ss 'GMT'", Locale.US)
            .withZone(ZoneOffset.UTC);

    private static final DateTimeFormatter RFC_850 = new DateTimeFormatterBuilder()
            .appendPattern("EEEE, dd-MMM-")
            .appendValueReduced(ChronoField.YEAR, 2, 2, 1970)
            .appendPattern(" HH:mm:ss 'GMT'")
            .toFormatter(Locale.US)
            .withZone(ZoneOffset.UTC);

    private static final DateTimeFormatter ASCTIME = new DateTimeFormatterBuilder()
            .appendPattern("EEE MMM ")
            .padNext(2)
            .appendValue(ChronoField.DAY_OF_MONTH)
            .appendPattern(" HH:mm:ss yyyy")
            .toFormatter(Locale.US)
            .withZone(ZoneOffset.UTC);

    private static final List<DateTimeFormatter> PARSERS = List.of(IMF_FIXDATE, RFC_850, ASCTIME);

    private HttpDateImfFixdateCodec() {
    }

    public static String format(Instant instant) {
        Objects.requireNonNull(instant, "instant must not be null");
        return IMF_FIXDATE.format(instant);
    }

    public static Instant parse(String httpDate) {
        Objects.requireNonNull(httpDate, "httpDate must not be null");
        String trimmed = httpDate.trim();
        for (DateTimeFormatter fmt : PARSERS) {
            try {
                return ZonedDateTime.parse(trimmed, fmt).toInstant();
            } catch (DateTimeParseException ignored) {
                // try next RFC 9110 format
            }
        }
        throw new IllegalArgumentException("Invalid RFC 9110 HTTP-date: " + httpDate);
    }
}

package com.msp.http.sunset;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * RFC 8594 {@code Sunset} and RFC 9745 / draft {@code Deprecation} API lifecycle header builder,
 * parser, {@code Link: <url>; rel="sunset"} helper, and lifecycle evaluator.
 */
public final class ApiLifecycleHeaders {

    /** RFC 9110 IMF-fixdate formatter used by RFC 8594 {@code Sunset}. */
    public static final DateTimeFormatter IMF_FIXDATE =
            DateTimeFormatter.ofPattern("EEE, dd MMM yyyy HH:mm:ss 'GMT'", Locale.US)
                    .withZone(ZoneOffset.UTC);

    private static final Pattern LINK_ENTRY_PATTERN =
            Pattern.compile("<([^<>\\r\\n]+)>\\s*((?:;[^,<>\\r\\n]*)*)");
    private static final Pattern REL_PARAM_PATTERN =
            Pattern.compile(";\\s*rel\\s*=\\s*(?:\"([^\"]+)\"|([^;\\s,]+))", Pattern.CASE_INSENSITIVE);

    private final Instant sunsetAt;
    private final boolean deprecatedFlag;
    private final Instant deprecatedAt;
    private final String sunsetLink;
    private final String deprecationLink;

    private ApiLifecycleHeaders(
            Instant sunsetAt,
            boolean deprecatedFlag,
            Instant deprecatedAt,
            String sunsetLink,
            String deprecationLink
    ) {
        this.sunsetAt = sunsetAt != null ? sunsetAt.truncatedTo(ChronoUnit.SECONDS) : null;
        this.deprecatedFlag = deprecatedFlag;
        this.deprecatedAt = deprecatedAt != null ? deprecatedAt.truncatedTo(ChronoUnit.SECONDS) : null;
        this.sunsetLink = sunsetLink;
        this.deprecationLink = deprecationLink;
    }

    public static Builder builder() {
        return new Builder();
    }

    /** Formats a single {@code Link} header value with {@code rel="sunset"}. */
    public static String formatSunsetLink(String url) {
        validateUrl(url, "sunsetLink");
        return "<" + url.trim() + ">; rel=\"sunset\"";
    }

    /** Formats a single {@code Link} header value with {@code rel="deprecation"}. */
    public static String formatDeprecationLink(String url) {
        validateUrl(url, "deprecationLink");
        return "<" + url.trim() + ">; rel=\"deprecation\"";
    }

    /** Formats an RFC 8594 {@code Sunset} header value (IMF-fixdate GMT). */
    public static String formatSunset(Instant sunsetAt) {
        Objects.requireNonNull(sunsetAt, "sunsetAt");
        return IMF_FIXDATE.format(sunsetAt.truncatedTo(ChronoUnit.SECONDS));
    }

    /** Formats an RFC 9745 {@code Deprecation} structured-field date header value ({@code @<epochSeconds>}). */
    public static String formatDeprecationDate(Instant deprecatedAt) {
        Objects.requireNonNull(deprecatedAt, "deprecatedAt");
        return "@" + deprecatedAt.truncatedTo(ChronoUnit.SECONDS).getEpochSecond();
    }

    /** Parses an RFC 8594 {@code Sunset} HTTP-date header value into an {@link Instant}. */
    public static Instant parseSunset(String headerValue) {
        String trimmed = requireCleanValue(headerValue, "Sunset");
        try {
            return ZonedDateTime.parse(trimmed, IMF_FIXDATE).toInstant();
        } catch (DateTimeParseException ignored) {
            // Fallback to RFC 1123
        }
        try {
            return ZonedDateTime.parse(trimmed, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant();
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Invalid RFC 8594 Sunset HTTP-date: " + trimmed, e);
        }
    }

    /**
     * Extracts the target URL for a given {@code rel} token (e.g., {@code "sunset"} or {@code "deprecation"})
     * from an HTTP {@code Link} header.
     */
    public static Optional<String> extractLinkByRel(String linkHeader, String rel) {
        if (linkHeader == null || linkHeader.isBlank() || rel == null || rel.isBlank()) {
            return Optional.empty();
        }
        String targetRel = rel.trim().toLowerCase(Locale.ROOT);
        Matcher entryMatcher = LINK_ENTRY_PATTERN.matcher(linkHeader);
        while (entryMatcher.find()) {
            String url = entryMatcher.group(1).trim();
            String params = entryMatcher.group(2);
            Matcher relMatcher = REL_PARAM_PATTERN.matcher(params);
            while (relMatcher.find()) {
                String relValue = relMatcher.group(1) != null ? relMatcher.group(1) : relMatcher.group(2);
                if (relValue != null) {
                    for (String token : relValue.trim().split("\\s+")) {
                        if (token.toLowerCase(Locale.ROOT).equals(targetRel)) {
                            return Optional.of(url);
                        }
                    }
                }
            }
        }
        return Optional.empty();
    }

    /**
     * Parses {@code Sunset}, {@code Deprecation}, and {@code Link} headers (case-insensitive map lookup).
     */
    public static ApiLifecycleHeaders parse(Map<String, String> headers) {
        Objects.requireNonNull(headers, "headers");
        String sunsetVal = findHeaderIgnoreCase(headers, "Sunset");
        String deprecationVal = findHeaderIgnoreCase(headers, "Deprecation");
        String linkVal = findHeaderIgnoreCase(headers, "Link");

        Builder builder = builder();
        if (sunsetVal != null && !sunsetVal.isBlank()) {
            builder.sunsetAt(parseSunset(sunsetVal));
        }
        if (deprecationVal != null && !deprecationVal.isBlank()) {
            String trimmed = requireCleanValue(deprecationVal, "Deprecation");
            if (trimmed.equalsIgnoreCase("true")) {
                builder.deprecatedNow();
            } else if (trimmed.startsWith("@")) {
                try {
                    long epochSeconds = Long.parseLong(trimmed.substring(1));
                    builder.deprecatedAt(Instant.ofEpochSecond(epochSeconds));
                } catch (NumberFormatException e) {
                    throw new IllegalArgumentException("Invalid RFC 9745 Deprecation date: " + trimmed, e);
                }
            } else {
                // Legacy draft HTTP-date Deprecation format
                builder.deprecatedAt(parseSunset(trimmed));
            }
        }
        if (linkVal != null && !linkVal.isBlank()) {
            extractLinkByRel(linkVal, "sunset").ifPresent(builder::sunsetLink);
            extractLinkByRel(linkVal, "deprecation").ifPresent(builder::deprecationLink);
        }
        return builder.build();
    }

    public Optional<Instant> sunsetAt() {
        return Optional.ofNullable(sunsetAt);
    }

    public Optional<Instant> deprecatedAt() {
        return Optional.ofNullable(deprecatedAt);
    }

    public boolean hasDeprecationFlag() {
        return deprecatedFlag;
    }

    public Optional<String> sunsetLink() {
        return Optional.ofNullable(sunsetLink);
    }

    public Optional<String> deprecationLink() {
        return Optional.ofNullable(deprecationLink);
    }

    /** Returns {@code true} if the endpoint is deprecated as of {@code clock.instant()}. */
    public boolean isDeprecated(Clock clock) {
        Objects.requireNonNull(clock, "clock");
        return isDeprecated(clock.instant());
    }

    /** Returns {@code true} if the endpoint is deprecated as of {@code now}. */
    public boolean isDeprecated(Instant now) {
        Objects.requireNonNull(now, "now");
        if (deprecatedFlag) {
            return true;
        }
        if (deprecatedAt != null && !now.isBefore(deprecatedAt)) {
            return true;
        }
        return isSunsetPassed(now);
    }

    /** Returns {@code true} if the {@code Sunset} timestamp is present and has been reached or passed. */
    public boolean isSunsetPassed(Clock clock) {
        Objects.requireNonNull(clock, "clock");
        return isSunsetPassed(clock.instant());
    }

    /** Returns {@code true} if the {@code Sunset} timestamp is present and {@code now >= sunsetAt}. */
    public boolean isSunsetPassed(Instant now) {
        Objects.requireNonNull(now, "now");
        return sunsetAt != null && !now.isBefore(sunsetAt);
    }

    /**
     * Returns whole days until {@code Sunset} relative to {@code clock.instant()} (negative if passed),
     * or empty if no {@code Sunset} header is set.
     */
    public OptionalLong daysUntilSunset(Clock clock) {
        Objects.requireNonNull(clock, "clock");
        return daysUntilSunset(clock.instant());
    }

    /**
     * Returns whole days until {@code Sunset} relative to {@code now} (negative if passed),
     * or empty if no {@code Sunset} header is set.
     */
    public OptionalLong daysUntilSunset(Instant now) {
        Objects.requireNonNull(now, "now");
        if (sunsetAt == null) {
            return OptionalLong.empty();
        }
        return OptionalLong.of(Duration.between(now, sunsetAt).toDays());
    }

    /** Evaluates the overall {@link ApiLifecycleStatus} as of {@code clock.instant()}. */
    public ApiLifecycleStatus evaluateStatus(Clock clock) {
        Objects.requireNonNull(clock, "clock");
        return evaluateStatus(clock.instant());
    }

    /** Evaluates the overall {@link ApiLifecycleStatus} as of {@code now}. */
    public ApiLifecycleStatus evaluateStatus(Instant now) {
        Objects.requireNonNull(now, "now");
        if (isSunsetPassed(now)) {
            return ApiLifecycleStatus.SUNSET_PASSED;
        }
        if (isDeprecated(now)) {
            return ApiLifecycleStatus.DEPRECATED;
        }
        return ApiLifecycleStatus.ACTIVE;
    }

    /**
     * Builds the HTTP response header map containing {@code Deprecation}, {@code Sunset}, and {@code Link}
     * (only populated headers are included).
     */
    public Map<String, String> toHttpHeaders() {
        Map<String, String> result = new LinkedHashMap<>();
        if (deprecatedAt != null) {
            result.put("Deprecation", formatDeprecationDate(deprecatedAt));
        } else if (deprecatedFlag) {
            result.put("Deprecation", "true");
        }
        if (sunsetAt != null) {
            result.put("Sunset", formatSunset(sunsetAt));
        }
        List<String> links = new ArrayList<>();
        if (deprecationLink != null) {
            links.add(formatDeprecationLink(deprecationLink));
        }
        if (sunsetLink != null) {
            links.add(formatSunsetLink(sunsetLink));
        }
        if (!links.isEmpty()) {
            result.put("Link", String.join(", ", links));
        }
        return Map.copyOf(result);
    }

    private static String findHeaderIgnoreCase(Map<String, String> headers, String name) {
        for (Map.Entry<String, String> entry : headers.entrySet()) {
            if (entry.getKey() != null && entry.getKey().equalsIgnoreCase(name)) {
                return entry.getValue();
            }
        }
        return null;
    }

    private static String requireCleanValue(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(fieldName + " header must not be null or blank");
        }
        if (value.indexOf('\r') >= 0 || value.indexOf('\n') >= 0) {
            throw new IllegalArgumentException(fieldName + " header must not contain CR/LF");
        }
        return value.trim();
    }

    private static void validateUrl(String url, String fieldName) {
        String clean = requireCleanValue(url, fieldName);
        if (clean.indexOf('<') >= 0 || clean.indexOf('>') >= 0) {
            throw new IllegalArgumentException(fieldName + " must not contain angle brackets: " + clean);
        }
    }

    public static final class Builder {
        private Instant sunsetAt;
        private boolean deprecatedFlag;
        private Instant deprecatedAt;
        private String sunsetLink;
        private String deprecationLink;

        private Builder() {
        }

        public Builder sunsetAt(Instant sunsetAt) {
            this.sunsetAt = Objects.requireNonNull(sunsetAt, "sunsetAt");
            return this;
        }

        public Builder deprecatedNow() {
            this.deprecatedFlag = true;
            this.deprecatedAt = null;
            return this;
        }

        public Builder deprecatedAt(Instant deprecatedAt) {
            this.deprecatedAt = Objects.requireNonNull(deprecatedAt, "deprecatedAt");
            this.deprecatedFlag = false;
            return this;
        }

        public Builder sunsetLink(String url) {
            validateUrl(url, "sunsetLink");
            this.sunsetLink = url.trim();
            return this;
        }

        public Builder deprecationLink(String url) {
            validateUrl(url, "deprecationLink");
            this.deprecationLink = url.trim();
            return this;
        }

        public ApiLifecycleHeaders build() {
            return new ApiLifecycleHeaders(sunsetAt, deprecatedFlag, deprecatedAt, sunsetLink, deprecationLink);
        }
    }
}

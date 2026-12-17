package com.msp.http.hsts;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Pure Java RFC 6797 HTTP Strict-Transport-Security (HSTS) builder, parser,
 * and Chromium/hstspreload.org preload eligibility validator.
 */
public final class HstsPreloadHeaderBuilder {

    /** Minimum max-age required by hstspreload.org: 1 year = 31,536,000 seconds. */
    public static final long PRELOAD_MIN_MAX_AGE_SECONDS = 31_536_000L;

    public record HstsHeader(long maxAgeSeconds, boolean includeSubDomains, boolean preload) {
        public HstsHeader {
            if (maxAgeSeconds < 0) {
                throw new IllegalArgumentException("maxAgeSeconds must be >= 0");
            }
        }

        public String toHeaderValue() {
            StringBuilder sb = new StringBuilder("max-age=").append(maxAgeSeconds);
            if (includeSubDomains) {
                sb.append("; includeSubDomains");
            }
            if (preload) {
                sb.append("; preload");
            }
            return sb.toString();
        }

        public List<String> preloadViolations() {
            List<String> violations = new ArrayList<>();
            if (maxAgeSeconds < PRELOAD_MIN_MAX_AGE_SECONDS) {
                violations.add("max-age must be at least " + PRELOAD_MIN_MAX_AGE_SECONDS + " seconds (1 year)");
            }
            if (!includeSubDomains) {
                violations.add("includeSubDomains directive is required for preload");
            }
            if (!preload) {
                violations.add("preload directive is required for preload");
            }
            return List.copyOf(violations);
        }

        public boolean isPreloadEligible() {
            return preloadViolations().isEmpty();
        }
    }

    private HstsPreloadHeaderBuilder() {
    }

    public static HstsHeader of(long maxAgeSeconds, boolean includeSubDomains, boolean preload) {
        return new HstsHeader(maxAgeSeconds, includeSubDomains, preload);
    }

    public static HstsHeader recommendedPreload() {
        return new HstsHeader(63_072_000L, true, true);
    }

    public static HstsHeader parse(String headerValue) {
        if (headerValue == null || headerValue.isBlank()) {
            throw new IllegalArgumentException("HSTS header must not be blank");
        }
        Long maxAge = null;
        boolean includeSubDomains = false;
        boolean preload = false;

        for (String rawPart : headerValue.split(";")) {
            String part = rawPart.trim();
            if (part.isEmpty()) continue;
            String lower = part.toLowerCase(Locale.ROOT);
            if (lower.startsWith("max-age=")) {
                String val = part.substring("max-age=".length()).trim();
                if (val.startsWith("\"") && val.endsWith("\"") && val.length() >= 2) {
                    val = val.substring(1, val.length() - 1);
                }
                maxAge = Long.parseLong(val);
            } else if ("includesubdomains".equals(lower)) {
                includeSubDomains = true;
            } else if ("preload".equals(lower)) {
                preload = true;
            }
        }
        if (maxAge == null) {
            throw new IllegalArgumentException("HSTS header missing required max-age directive");
        }
        return new HstsHeader(maxAge, includeSubDomains, preload);
    }
}

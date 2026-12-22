package com.msp.http.referrer;

import java.net.URI;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

/**
 * Evaluates W3C {@code Referrer-Policy} directives to compute the exact {@code Referer} header
 * value sent when navigating or fetching from a source URL to a target URL.
 */
public final class ReferrerPolicyEvaluator {

    public enum Policy {
        NO_REFERRER("no-referrer"),
        NO_REFERRER_WHEN_DOWNGRADE("no-referrer-when-downgrade"),
        ORIGIN("origin"),
        ORIGIN_WHEN_CROSS_ORIGIN("origin-when-cross-origin"),
        SAME_ORIGIN("same-origin"),
        STRICT_ORIGIN("strict-origin"),
        STRICT_ORIGIN_WHEN_CROSS_ORIGIN("strict-origin-when-cross-origin"),
        UNSAFE_URL("unsafe-url");

        private final String headerToken;

        Policy(String headerToken) {
            this.headerToken = headerToken;
        }

        public String headerToken() {
            return headerToken;
        }

        public static Policy parse(String raw) {
            Objects.requireNonNull(raw, "policy cannot be null");
            String norm = raw.trim().toLowerCase(Locale.ROOT);
            for (Policy p : values()) {
                if (p.headerToken.equals(norm)) {
                    return p;
                }
            }
            throw new IllegalArgumentException("Unsupported Referrer-Policy: " + raw);
        }
    }

    private ReferrerPolicyEvaluator() {}

    public static Optional<String> evaluate(Policy policy, String sourceUrl, String targetUrl) {
        Objects.requireNonNull(policy, "policy cannot be null");
        Objects.requireNonNull(sourceUrl, "sourceUrl cannot be null");
        Objects.requireNonNull(targetUrl, "targetUrl cannot be null");

        URI src = URI.create(sourceUrl);
        URI dst = URI.create(targetUrl);
        String srcScheme = lower(src.getScheme());
        String dstScheme = lower(dst.getScheme());
        if (!"http".equals(srcScheme) && !"https".equals(srcScheme)) {
            return Optional.empty();
        }

        boolean downgrade = "https".equals(srcScheme) && "http".equals(dstScheme);
        boolean sameOrigin = isSameOrigin(src, dst);
        String strippedFull = stripForReferrer(src);
        String originOnly = originString(src);

        return switch (policy) {
            case NO_REFERRER -> Optional.empty();
            case NO_REFERRER_WHEN_DOWNGRADE -> downgrade ? Optional.empty() : Optional.of(strippedFull);
            case ORIGIN -> Optional.of(originOnly);
            case ORIGIN_WHEN_CROSS_ORIGIN -> Optional.of(sameOrigin ? strippedFull : originOnly);
            case SAME_ORIGIN -> sameOrigin ? Optional.of(strippedFull) : Optional.empty();
            case STRICT_ORIGIN -> downgrade ? Optional.empty() : Optional.of(originOnly);
            case STRICT_ORIGIN_WHEN_CROSS_ORIGIN -> {
                if (sameOrigin) {
                    yield Optional.of(strippedFull);
                }
                yield downgrade ? Optional.empty() : Optional.of(originOnly);
            }
            case UNSAFE_URL -> Optional.of(strippedFull);
        };
    }

    private static boolean isSameOrigin(URI a, URI b) {
        return lower(a.getScheme()).equals(lower(b.getScheme()))
                && lower(a.getHost()).equals(lower(b.getHost()))
                && effectivePort(a) == effectivePort(b);
    }

    private static int effectivePort(URI uri) {
        if (uri.getPort() != -1) {
            return uri.getPort();
        }
        return "https".equals(lower(uri.getScheme())) ? 443 : 80;
    }

    private static String originString(URI uri) {
        StringBuilder sb = new StringBuilder();
        sb.append(lower(uri.getScheme())).append("://").append(lower(uri.getHost()));
        int port = uri.getPort();
        if (port != -1 && port != ("https".equals(lower(uri.getScheme())) ? 443 : 80)) {
            sb.append(':').append(port);
        }
        sb.append('/');
        return sb.toString();
    }

    private static String stripForReferrer(URI uri) {
        StringBuilder sb = new StringBuilder();
        sb.append(lower(uri.getScheme())).append("://").append(lower(uri.getHost()));
        int port = uri.getPort();
        if (port != -1 && port != ("https".equals(lower(uri.getScheme())) ? 443 : 80)) {
            sb.append(':').append(port);
        }
        String path = uri.getRawPath();
        sb.append((path == null || path.isEmpty()) ? "/" : path);
        if (uri.getRawQuery() != null) {
            sb.append('?').append(uri.getRawQuery());
        }
        return sb.toString();
    }

    private static String lower(String s) {
        return s == null ? "" : s.toLowerCase(Locale.ROOT);
    }
}

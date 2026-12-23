package com.msp.http.wwwauth;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pure Java 21 RFC 9110 WWW-Authenticate multi-scheme challenge header builder and parser.
 */
public final class WwwAuthenticateChallengeCodec {

    private static final Pattern PARAM_PATTERN = Pattern.compile("([a-zA-Z0-9_-]+)\\s*=\\s*(?:\"([^\"]*)\"|([^,\\s]+))");

    public record Challenge(String scheme, Map<String, String> parameters) {
        public static Challenge basic(String realm, boolean utf8Charset) {
            Map<String, String> p = new LinkedHashMap<>();
            p.put("realm", realm);
            if (utf8Charset) {
                p.put("charset", "UTF-8");
            }
            return new Challenge("Basic", Collections.unmodifiableMap(p));
        }

        public static Challenge bearer(String realm, String error, String errorDescription) {
            Map<String, String> p = new LinkedHashMap<>();
            if (realm != null) p.put("realm", realm);
            if (error != null) p.put("error", error);
            if (errorDescription != null) p.put("error_description", errorDescription);
            return new Challenge("Bearer", Collections.unmodifiableMap(p));
        }

        public String format() {
            StringBuilder sb = new StringBuilder(scheme);
            if (!parameters.isEmpty()) {
                sb.append(' ');
                boolean first = true;
                for (Map.Entry<String, String> e : parameters.entrySet()) {
                    if (!first) sb.append(", ");
                    first = false;
                    sb.append(e.getKey()).append("=\"").append(e.getValue().replace("\"", "\\\"")).append('"');
                }
            }
            return sb.toString();
        }
    }

    private WwwAuthenticateChallengeCodec() {
    }

    public static String buildHeader(List<Challenge> challenges) {
        Objects.requireNonNull(challenges, "challenges must not be null");
        return String.join(", ", challenges.stream().map(Challenge::format).toList());
    }

    public static List<Challenge> parseHeader(String header) {
        Objects.requireNonNull(header, "header must not be null");
        List<Challenge> out = new ArrayList<>();
        // Split at whitespace-preceded scheme tokens (Basic/Bearer/Digest/etc.)
        String[] segments = header.trim().split(",\\s*(?=[A-Za-z][A-Za-z0-9_-]*(?:\\s+|$))");
        for (String seg : segments) {
            String trimmed = seg.trim();
            if (trimmed.isEmpty()) continue;
            int space = trimmed.indexOf(' ');
            String scheme = space < 0 ? trimmed : trimmed.substring(0, space);
            String paramPart = space < 0 ? "" : trimmed.substring(space + 1);
            if (paramPart.contains("=") || space < 0) {
                Map<String, String> params = new LinkedHashMap<>();
                Matcher m = PARAM_PATTERN.matcher(paramPart);
                while (m.find()) {
                    params.put(m.group(1), m.group(2) != null ? m.group(2) : m.group(3));
                }
                out.add(new Challenge(scheme, Collections.unmodifiableMap(params)));
            }
        }
        return List.copyOf(out);
    }
}

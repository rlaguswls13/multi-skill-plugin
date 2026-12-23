package com.msp.http.mediatype;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Pure Java 21 RFC 9110 Media Type (MIME) parser, wildcard matcher, and Accept header negotiator.
 */
public final class MediaTypeMatcherParser {

    public record MediaType(String type, String subtype, Map<String, String> parameters) {
        public double quality() {
            String q = parameters.get("q");
            if (q == null) return 1.0;
            try {
                double val = Double.parseDouble(q);
                return Math.max(0.0, Math.min(1.0, val));
            } catch (NumberFormatException e) {
                return 0.0;
            }
        }

        public boolean matches(MediaType candidate) {
            boolean typeMatch = "*".equals(type) || type.equals(candidate.type);
            boolean subMatch = "*".equals(subtype) || subtype.equals(candidate.subtype);
            return typeMatch && subMatch;
        }

        public int specificity() {
            int s = 0;
            if (!"*".equals(type)) s += 2;
            if (!"*".equals(subtype)) s += 1;
            return s;
        }

        @Override
        public String toString() {
            StringBuilder sb = new StringBuilder(type).append('/').append(subtype);
            parameters.forEach((k, v) -> sb.append("; ").append(k).append('=').append(v));
            return sb.toString();
        }
    }

    private MediaTypeMatcherParser() {
    }

    public static MediaType parse(String raw) {
        Objects.requireNonNull(raw, "raw must not be null");
        String[] parts = raw.trim().split(";");
        String essence = parts[0].trim().toLowerCase(Locale.ROOT);
        int slash = essence.indexOf('/');
        if (slash <= 0 || slash == essence.length() - 1) {
            throw new IllegalArgumentException("Invalid media type: " + raw);
        }
        String type = essence.substring(0, slash).trim();
        String subtype = essence.substring(slash + 1).trim();
        Map<String, String> params = new LinkedHashMap<>();
        for (int i = 1; i < parts.length; i++) {
            String p = parts[i].trim();
            int eq = p.indexOf('=');
            if (eq > 0) {
                String k = p.substring(0, eq).trim().toLowerCase(Locale.ROOT);
                String v = p.substring(eq + 1).trim();
                if (v.length() >= 2 && v.startsWith("\"") && v.endsWith("\"")) {
                    v = v.substring(1, v.length() - 1);
                }
                params.put(k, v);
            }
        }
        return new MediaType(type, subtype, Collections.unmodifiableMap(params));
    }

    public static Optional<MediaType> negotiate(String acceptHeader, List<String> supportedTypes) {
        Objects.requireNonNull(supportedTypes, "supportedTypes must not be null");
        if (supportedTypes.isEmpty()) return Optional.empty();
        List<MediaType> supported = supportedTypes.stream().map(MediaTypeMatcherParser::parse).toList();
        if (acceptHeader == null || acceptHeader.isBlank()) {
            return Optional.of(supported.get(0));
        }
        List<MediaType> accepted = new ArrayList<>();
        for (String item : acceptHeader.split(",")) {
            if (!item.isBlank()) {
                accepted.add(parse(item));
            }
        }
        accepted.sort(Comparator.comparingDouble(MediaType::quality).reversed()
                .thenComparing(Comparator.comparingInt(MediaType::specificity).reversed()));

        for (MediaType pref : accepted) {
            if (pref.quality() <= 0.0) continue;
            for (MediaType cand : supported) {
                if (pref.matches(cand)) {
                    return Optional.of(cand);
                }
            }
        }
        return Optional.empty();
    }
}

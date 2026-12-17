package com.msp.http.permspolicy;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Pure Java W3C Permissions-Policy header builder and parser.
 * Formats structured-field allowlists such as {@code geolocation=(self "https://maps.example.com"), camera=()}.
 */
public final class PermissionsPolicyBuilder {

    private final Map<String, AllowList> policies = new LinkedHashMap<>();

    public record AllowList(boolean wildcard, boolean allowSelf, Set<String> origins) {
        public AllowList {
            origins = origins == null ? Set.of() : Collections.unmodifiableSet(new LinkedHashSet<>(origins));
        }

        public String format() {
            if (wildcard) {
                return "*";
            }
            List<String> items = new ArrayList<>();
            if (allowSelf) {
                items.add("self");
            }
            for (String origin : origins) {
                items.add("\"" + origin + "\"");
            }
            return "(" + String.join(" ", items) + ")";
        }
    }

    public PermissionsPolicyBuilder deny(String feature) {
        policies.put(normalizeFeature(feature), new AllowList(false, false, Set.of()));
        return this;
    }

    public PermissionsPolicyBuilder allowSelf(String feature) {
        policies.put(normalizeFeature(feature), new AllowList(false, true, Set.of()));
        return this;
    }

    public PermissionsPolicyBuilder allowAll(String feature) {
        policies.put(normalizeFeature(feature), new AllowList(true, false, Set.of()));
        return this;
    }

    public PermissionsPolicyBuilder allow(String feature, boolean includeSelf, String... origins) {
        Set<String> set = new LinkedHashSet<>();
        if (origins != null) {
            for (String o : origins) {
                if (o == null || o.isBlank() || o.contains("\"") || o.contains("\r") || o.contains("\n")) {
                    throw new IllegalArgumentException("Invalid origin: " + o);
                }
                set.add(o.trim());
            }
        }
        policies.put(normalizeFeature(feature), new AllowList(false, includeSelf, set));
        return this;
    }

    public String build() {
        List<String> parts = new ArrayList<>();
        policies.forEach((feature, list) -> parts.add(feature + "=" + list.format()));
        return String.join(", ", parts);
    }

    public Map<String, AllowList> policies() {
        return Collections.unmodifiableMap(new LinkedHashMap<>(policies));
    }

    public static PermissionsPolicyBuilder parse(String headerValue) {
        PermissionsPolicyBuilder builder = new PermissionsPolicyBuilder();
        if (headerValue == null || headerValue.isBlank()) {
            return builder;
        }
        for (String entry : headerValue.split(",")) {
            String trimmed = entry.trim();
            if (trimmed.isEmpty()) continue;
            int eq = trimmed.indexOf('=');
            if (eq <= 0) {
                throw new IllegalArgumentException("Malformed Permissions-Policy item: " + trimmed);
            }
            String feature = normalizeFeature(trimmed.substring(0, eq));
            String rhs = trimmed.substring(eq + 1).trim();
            if ("*".equals(rhs)) {
                builder.allowAll(feature);
            } else if (rhs.startsWith("(") && rhs.endsWith(")")) {
                String inner = rhs.substring(1, rhs.length() - 1).trim();
                if (inner.isEmpty()) {
                    builder.deny(feature);
                } else {
                    boolean self = false;
                    List<String> origins = new ArrayList<>();
                    for (String tok : inner.split("\\s+")) {
                        if ("self".equals(tok)) {
                            self = true;
                        } else if (tok.startsWith("\"") && tok.endsWith("\"") && tok.length() >= 2) {
                            origins.add(tok.substring(1, tok.length() - 1));
                        } else {
                            throw new IllegalArgumentException("Invalid allowlist token: " + tok);
                        }
                    }
                    builder.allow(feature, self, origins.toArray(String[]::new));
                }
            } else {
                throw new IllegalArgumentException("Malformed allowlist: " + rhs);
            }
        }
        return builder;
    }

    private static String normalizeFeature(String feature) {
        if (feature == null || !feature.trim().matches("[a-zA-Z0-9-]+")) {
            throw new IllegalArgumentException("Invalid feature name: " + feature);
        }
        return feature.trim().toLowerCase(Locale.ROOT);
    }
}

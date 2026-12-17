package com.msp.http.csp;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Pure Java Content-Security-Policy (CSP Level 3) header builder, parser, and security validator.
 */
public final class CspPolicyBuilder {

    public record ValidationFinding(String directive, String severity, String message) {}

    private final Map<String, Set<String>> directives = new LinkedHashMap<>();

    public CspPolicyBuilder directive(String name, String... sources) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("directive name must not be blank");
        }
        String norm = name.trim().toLowerCase(Locale.ROOT);
        Set<String> set = directives.computeIfAbsent(norm, k -> new LinkedHashSet<>());
        if (sources != null) {
            for (String s : sources) {
                if (s != null && !s.isBlank()) {
                    String trimmed = s.trim();
                    if (trimmed.contains(";") || trimmed.contains("\r") || trimmed.contains("\n")) {
                        throw new IllegalArgumentException("Illegal character in CSP source: " + trimmed);
                    }
                    set.add(trimmed);
                }
            }
        }
        return this;
    }

    public CspPolicyBuilder defaultSrc(String... sources) {
        return directive("default-src", sources);
    }

    public CspPolicyBuilder scriptSrc(String... sources) {
        return directive("script-src", sources);
    }

    public CspPolicyBuilder styleSrc(String... sources) {
        return directive("style-src", sources);
    }

    public CspPolicyBuilder objectSrc(String... sources) {
        return directive("object-src", sources);
    }

    public CspPolicyBuilder frameAncestors(String... sources) {
        return directive("frame-ancestors", sources);
    }

    public CspPolicyBuilder upgradeInsecureRequests() {
        directives.computeIfAbsent("upgrade-insecure-requests", k -> new LinkedHashSet<>());
        return this;
    }

    public String build() {
        List<String> parts = new ArrayList<>();
        for (Map.Entry<String, Set<String>> e : directives.entrySet()) {
            if (e.getValue().isEmpty()) {
                parts.add(e.getKey());
            } else {
                parts.add(e.getKey() + " " + String.join(" ", e.getValue()));
            }
        }
        return String.join("; ", parts);
    }

    public Map<String, Set<String>> directives() {
        Map<String, Set<String>> copy = new LinkedHashMap<>();
        directives.forEach((k, v) -> copy.put(k, Collections.unmodifiableSet(new LinkedHashSet<>(v))));
        return Collections.unmodifiableMap(copy);
    }

    public List<ValidationFinding> audit() {
        List<ValidationFinding> findings = new ArrayList<>();
        if (!directives.containsKey("default-src")) {
            findings.add(new ValidationFinding("default-src", "HIGH", "Missing default-src fallback directive"));
        }
        for (Map.Entry<String, Set<String>> e : directives.entrySet()) {
            String dir = e.getKey();
            for (String src : e.getValue()) {
                if ("'unsafe-inline'".equalsIgnoreCase(src) && ("script-src".equals(dir) || "default-src".equals(dir))) {
                    findings.add(new ValidationFinding(dir, "HIGH", "Disallowed 'unsafe-inline' in " + dir));
                }
                if ("'unsafe-eval'".equalsIgnoreCase(src)) {
                    findings.add(new ValidationFinding(dir, "HIGH", "Disallowed 'unsafe-eval' in " + dir));
                }
                if ("*".equals(src) && ("script-src".equals(dir) || "default-src".equals(dir))) {
                    findings.add(new ValidationFinding(dir, "HIGH", "Wildcard '*' source in " + dir));
                }
            }
        }
        return List.copyOf(findings);
    }

    public static CspPolicyBuilder parse(String header) {
        CspPolicyBuilder builder = new CspPolicyBuilder();
        if (header == null || header.isBlank()) {
            return builder;
        }
        for (String segment : header.split(";")) {
            String trimmed = segment.trim();
            if (trimmed.isEmpty()) continue;
            String[] tokens = trimmed.split("\\s+");
            if (tokens.length == 1) {
                builder.directive(tokens[0]);
            } else {
                String[] sources = new String[tokens.length - 1];
                System.arraycopy(tokens, 1, sources, 0, sources.length);
                builder.directive(tokens[0], sources);
            }
        }
        return builder;
    }
}

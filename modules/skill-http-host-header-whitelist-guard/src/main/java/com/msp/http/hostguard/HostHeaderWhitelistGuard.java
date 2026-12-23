package com.msp.http.hostguard;

import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Validates incoming HTTP {@code Host} headers against an explicit allowlist of exact hosts
 * and single-level wildcard domains ({@code *.example.com}) to prevent Host Header Injection.
 */
public final class HostHeaderWhitelistGuard {

    private static final Pattern VALID_HOST = Pattern.compile("^[a-z0-9]([a-z0-9-]{0,61}[a-z0-9])?(\\.[a-z0-9]([a-z0-9-]{0,61}[a-z0-9])?)*$");

    private final Set<String> exactHosts;
    private final Set<String> wildcardSuffixes;

    public HostHeaderWhitelistGuard(Set<String> allowedPatterns) {
        Objects.requireNonNull(allowedPatterns, "allowedPatterns must not be null");
        Set<String> exact = new LinkedHashSet<>();
        Set<String> wild = new LinkedHashSet<>();
        for (String p : allowedPatterns) {
            if (p == null || p.isBlank()) continue;
            String norm = p.trim().toLowerCase(Locale.ROOT);
            if (norm.startsWith("*.")) {
                wild.add(norm.substring(1)); // keep leading '.'
            } else {
                exact.add(norm);
            }
        }
        this.exactHosts = Set.copyOf(exact);
        this.wildcardSuffixes = Set.copyOf(wild);
    }

    public boolean isAllowed(String hostHeader) {
        if (hostHeader == null || hostHeader.isBlank()) return false;
        String trimmed = hostHeader.trim().toLowerCase(Locale.ROOT);
        if (trimmed.contains("/") || trimmed.contains("@") || trimmed.contains(" ") || trimmed.contains("\\")) {
            return false;
        }
        String hostOnly = stripPort(trimmed);
        if (hostOnly == null || !VALID_HOST.matcher(hostOnly).matches()) {
            return false;
        }
        if (exactHosts.contains(hostOnly)) {
            return true;
        }
        for (String suffix : wildcardSuffixes) {
            if (hostOnly.endsWith(suffix) && hostOnly.length() > suffix.length()) {
                return true;
            }
        }
        return false;
    }

    private static String stripPort(String hostHeader) {
        int colon = hostHeader.indexOf(':');
        if (colon < 0) return hostHeader;
        if (hostHeader.indexOf(':', colon + 1) >= 0) return null; // multiple colons
        String portStr = hostHeader.substring(colon + 1);
        try {
            int port = Integer.parseInt(portStr);
            if (port < 1 || port > 65535) return null;
        } catch (NumberFormatException e) {
            return null;
        }
        return hostHeader.substring(0, colon);
    }
}

package com.msp.val.openredirect;

import java.net.URI;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Pure Java 21 open-redirect target guard validating relative paths and allowlisted HTTPS/HTTP hosts.
 */
public final class OpenRedirectTargetGuard {

    private OpenRedirectTargetGuard() {
    }

    public static boolean isSafeRedirect(String target, Set<String> allowedHosts) {
        Objects.requireNonNull(allowedHosts, "allowedHosts must not be null");
        if (target == null || target.isBlank()) {
            return false;
        }
        String trimmed = target.trim();
        for (int i = 0; i < trimmed.length(); i++) {
            char c = trimmed.charAt(i);
            if (c < 0x20 || c == 0x7f || c == '\\') {
                return false;
            }
        }
        if (trimmed.startsWith("/")) {
            return !trimmed.startsWith("//");
        }
        URI uri;
        try {
            uri = URI.create(trimmed);
        } catch (IllegalArgumentException e) {
            return false;
        }
        String scheme = uri.getScheme();
        String host = uri.getHost();
        if (scheme == null || host == null) {
            return false;
        }
        String s = scheme.toLowerCase(Locale.ROOT);
        if (!s.equals("https") && !s.equals("http")) {
            return false;
        }
        Set<String> normalized = allowedHosts.stream()
                .map(h -> h.trim().toLowerCase(Locale.ROOT))
                .collect(Collectors.toSet());
        return normalized.contains(host.toLowerCase(Locale.ROOT));
    }
}

package com.msp.val.cssguard;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pure Java CSS URL protocol and dangerous construct guard.
 * Blocks {@code javascript:}, {@code vbscript:}, {@code data:text/html}, {@code expression(...)},
 * and {@code @import} directives in untrusted CSS snippets.
 */
public final class CssUrlProtocolGuard {

    public record InspectionResult(boolean safe, List<String> violations) {}

    private static final Pattern URL_CALL = Pattern.compile("(?i)url\\s*\\(\\s*['\"]?([^)'\"\\s]+)['\"]?\\s*\\)");
    private static final Pattern DANGEROUS_CONSTRUCT = Pattern.compile("(?i)(@import|expression\\s*\\(|behavior\\s*:|-moz-binding\\s*:)");
    private static final Set<String> ALLOWED_SCHEMES = Set.of("https", "http");

    private CssUrlProtocolGuard() {
    }

    public static InspectionResult inspect(String css) {
        if (css == null || css.isBlank()) {
            return new InspectionResult(true, List.of());
        }
        String stripped = css.replaceAll("/\\*.*?\\*/", "");
        List<String> violations = new ArrayList<>();

        Matcher dm = DANGEROUS_CONSTRUCT.matcher(stripped);
        while (dm.find()) {
            violations.add("Disallowed CSS construct: " + dm.group(1).trim());
        }

        Matcher um = URL_CALL.matcher(stripped);
        while (um.find()) {
            String target = um.group(1).trim();
            if (!isSafeUrl(target)) {
                violations.add("Disallowed CSS url() scheme: " + target);
            }
        }
        return new InspectionResult(violations.isEmpty(), List.copyOf(violations));
    }

    public static boolean isSafeUrl(String rawUrl) {
        if (rawUrl == null || rawUrl.isBlank()) return false;
        String clean = rawUrl.replaceAll("[\\x00-\\x20]+", "");
        if (clean.startsWith("/") && !clean.startsWith("//")) return true;
        int colon = clean.indexOf(':');
        if (colon < 0) return true; // relative path
        String scheme = clean.substring(0, colon).toLowerCase(Locale.ROOT);
        return ALLOWED_SCHEMES.contains(scheme);
    }
}

package com.msp.cloud.profile;

import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Evaluates Spring/Cloud-style profile activation expressions supporting {@code !} (NOT),
 * {@code &} (AND), {@code |} (OR), and parentheses {@code (...)}.
 */
public final class EnvProfileActivator {

    private final String expr;
    private final Set<String> activeProfiles;
    private int pos;

    private EnvProfileActivator(String expr, Set<String> activeProfiles) {
        this.expr = expr;
        this.activeProfiles = activeProfiles;
    }

    public static boolean matches(String profileExpression, Set<String> activeProfiles) {
        Objects.requireNonNull(profileExpression, "profileExpression");
        Objects.requireNonNull(activeProfiles, "activeProfiles");
        String trimmed = profileExpression.trim();
        if (trimmed.isEmpty()) throw new IllegalArgumentException("profileExpression must not be blank");
        Set<String> norm = activeProfiles.stream()
                .filter(Objects::nonNull)
                .map(s -> s.trim().toLowerCase(Locale.ROOT))
                .collect(Collectors.toSet());
        EnvProfileActivator eval = new EnvProfileActivator(trimmed, norm);
        boolean res = eval.parseOr();
        eval.skipWs();
        if (eval.pos != eval.expr.length()) {
            throw new IllegalArgumentException("Unexpected trailing characters at pos " + eval.pos);
        }
        return res;
    }

    private boolean parseOr() {
        boolean left = parseAnd();
        while (true) {
            skipWs();
            if (match('|')) left = left | parseAnd();
            else break;
        }
        return left;
    }

    private boolean parseAnd() {
        boolean left = parseNot();
        while (true) {
            skipWs();
            if (match('&')) left = left & parseNot();
            else break;
        }
        return left;
    }

    private boolean parseNot() {
        skipWs();
        if (match('!')) return !parseNot();
        return parseAtom();
    }

    private boolean parseAtom() {
        skipWs();
        if (match('(')) {
            boolean inner = parseOr();
            skipWs();
            if (!match(')')) throw new IllegalArgumentException("Missing closing ')'");
            return inner;
        }
        int start = pos;
        while (pos < expr.length()) {
            char c = expr.charAt(pos);
            if (Character.isLetterOrDigit(c) || c == '-' || c == '_' || c == '.') pos++;
            else break;
        }
        if (pos == start) throw new IllegalArgumentException("Expected profile name at pos " + pos);
        String name = expr.substring(start, pos).toLowerCase(Locale.ROOT);
        return activeProfiles.contains(name);
    }

    private void skipWs() { while (pos < expr.length() && Character.isWhitespace(expr.charAt(pos))) pos++; }
    private boolean match(char c) { if (pos < expr.length() && expr.charAt(pos) == c) { pos++; return true; } return false; }
}

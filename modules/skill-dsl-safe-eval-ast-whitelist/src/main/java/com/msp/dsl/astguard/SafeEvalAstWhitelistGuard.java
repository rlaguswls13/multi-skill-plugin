package com.msp.dsl.astguard;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pure Java 21 safe expression whitelist guard blocking dangerous tokens and unauthorized identifiers.
 */
public final class SafeEvalAstWhitelistGuard {

    private static final Pattern IDENT = Pattern.compile("[A-Za-z_][A-Za-z0-9_]*");
    private static final Set<String> BLOCKED_KEYWORDS = Set.of(
            "Runtime", "ProcessBuilder", "Class", "ClassLoader", "System", "Thread",
            "new", "exec", "eval", "import", "getClass", "forName", "invoke");

    public record CheckResult(boolean safe, List<String> violations) {
        public CheckResult {
            violations = List.copyOf(violations);
        }
    }

    private SafeEvalAstWhitelistGuard() {
    }

    public static CheckResult check(String expression, Set<String> allowedIdentifiers) {
        Objects.requireNonNull(expression, "expression must not be null");
        Objects.requireNonNull(allowedIdentifiers, "allowedIdentifiers must not be null");
        List<String> violations = new ArrayList<>();
        if (expression.indexOf(';') >= 0) {
            violations.add("Forbidden statement separator ';'");
        }
        Matcher m = IDENT.matcher(expression);
        while (m.find()) {
            String tok = m.group();
            if (BLOCKED_KEYWORDS.contains(tok)) {
                violations.add("Blocked token: " + tok);
            } else if (!allowedIdentifiers.contains(tok)) {
                violations.add("Unauthorized identifier: " + tok);
            }
        }
        return new CheckResult(violations.isEmpty(), violations);
    }
}

package com.msp.val.xpathguard;

import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Pure Java 21 XPath 1.0 injection sanitizer using safe literal quoting and payload heuristics.
 */
public final class XPathInjectionSanitizer {

    private static final Pattern SUSPICIOUS = Pattern.compile(
            "(?i)('\\s*or\\s*'1'\\s*=\\s*'1|\"\\s*or\\s*\"1\"\\s*=\\s*\"1|\\bor\\s+1\\s*=\\s*1\\b|\\]\\s*\\|\\s*/|count\\s*\\(\\s*//)");

    private XPathInjectionSanitizer() {
    }

    public static String quoteLiteral(String input) {
        Objects.requireNonNull(input, "input must not be null");
        if (!input.contains("'")) {
            return "'" + input + "'";
        }
        if (!input.contains("\"")) {
            return "\"" + input + "\"";
        }
        StringBuilder sb = new StringBuilder("concat(");
        String[] parts = input.split("'", -1);
        for (int i = 0; i < parts.length; i++) {
            if (i > 0) sb.append(", \"'\", ");
            sb.append('\'').append(parts[i]).append('\'');
        }
        return sb.append(')').toString();
    }

    public static boolean isSuspicious(String input) {
        return input != null && SUSPICIOUS.matcher(input).find();
    }
}

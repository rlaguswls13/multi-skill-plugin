package com.msp.http.antpath;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Ant/Spring-style URL path pattern matcher supporting ?, *, **, and {var} template extraction.
 */
public final class AntPathPatternMatcher {

    private final String pattern;
    private final Pattern regex;
    private final List<String> variableNames;

    public AntPathPatternMatcher(String pattern) {
        this.pattern = Objects.requireNonNull(pattern, "pattern must not be null");
        List<String> vars = new ArrayList<>();
        this.regex = compile(pattern, vars);
        this.variableNames = List.copyOf(vars);
    }

    public boolean matches(String path) {
        if (path == null) return false;
        return regex.matcher(path).matches();
    }

    public Map<String, String> extractVariables(String path) {
        if (path == null) return Map.of();
        Matcher m = regex.matcher(path);
        if (!m.matches()) {
            throw new IllegalArgumentException("Path '" + path + "' does not match pattern '" + pattern + "'");
        }
        Map<String, String> out = new LinkedHashMap<>();
        for (int i = 0; i < variableNames.size(); i++) {
            out.put(variableNames.get(i), m.group(i + 1));
        }
        return Collections.unmodifiableMap(out);
    }

    public String pattern() {
        return pattern;
    }

    public static boolean matches(String pattern, String path) {
        return new AntPathPatternMatcher(pattern).matches(path);
    }

    private static Pattern compile(String pat, List<String> vars) {
        StringBuilder sb = new StringBuilder("^");
        int i = 0;
        while (i < pat.length()) {
            char c = pat.charAt(i);
            if (c == '*' && i + 1 < pat.length() && pat.charAt(i + 1) == '*') {
                if (i + 2 < pat.length() && pat.charAt(i + 2) == '/') {
                    sb.append("(?:.*/)?");
                    i += 3;
                } else {
                    sb.append(".*");
                    i += 2;
                }
            } else if (c == '*') {
                sb.append("[^/]*");
                i++;
            } else if (c == '?') {
                sb.append("[^/]");
                i++;
            } else if (c == '{') {
                int close = pat.indexOf('}', i + 1);
                if (close < 0) {
                    throw new IllegalArgumentException("Unclosed '{' in pattern: " + pat);
                }
                String varName = pat.substring(i + 1, close).trim();
                vars.add(varName);
                sb.append("([^/]+)");
                i = close + 1;
            } else {
                if ("\\[](){}.+^$|".indexOf(c) >= 0) {
                    sb.append('\\');
                }
                sb.append(c);
                i++;
            }
        }
        sb.append('$');
        return Pattern.compile(sb.toString());
    }
}

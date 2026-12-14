package com.msp.sys.gitignore;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * .gitignore rule parser &amp; path matcher supporting *, **, ?, negation (!), comments, and dir-only rules (Pure Java 21).
 */
public final class GitignorePathFilter {

    private record Rule(Pattern regex, boolean negated, boolean directoryOnly) {}

    private final List<Rule> rules;

    private GitignorePathFilter(List<Rule> rules) {
        this.rules = List.copyOf(rules);
    }

    public static GitignorePathFilter parse(String gitignoreContent) {
        Objects.requireNonNull(gitignoreContent, "gitignoreContent");
        List<Rule> parsed = new ArrayList<>();
        for (String rawLine : gitignoreContent.split("\\r?\\n")) {
            String line = rawLine.trim();
            if (line.isEmpty() || line.startsWith("#")) continue;
            boolean negated = line.startsWith("!");
            if (negated) line = line.substring(1);
            boolean dirOnly = line.endsWith("/");
            if (dirOnly) line = line.substring(0, line.length() - 1);
            if (line.isEmpty()) continue;
            parsed.add(new Rule(compileGlob(line), negated, dirOnly));
        }
        return new GitignorePathFilter(parsed);
    }

    public boolean isIgnored(String relativePath, boolean isDirectory) {
        Objects.requireNonNull(relativePath, "relativePath");
        String norm = relativePath.replace('\\', '/');
        while (norm.startsWith("/")) norm = norm.substring(1);
        while (norm.endsWith("/")) norm = norm.substring(0, norm.length() - 1);

        boolean ignored = false;
        for (Rule rule : rules) {
            if (rule.directoryOnly() && !isDirectory) continue;
            if (rule.regex().matcher(norm).matches()) {
                ignored = !rule.negated();
            }
        }
        return ignored;
    }

    private static Pattern compileGlob(String pattern) {
        boolean anchored = pattern.startsWith("/") || pattern.contains("/");
        String p = pattern.startsWith("/") ? pattern.substring(1) : pattern;
        StringBuilder sb = new StringBuilder(anchored ? "^" : "^(?:.*/)?");
        for (int i = 0; i < p.length(); i++) {
            char c = p.charAt(i);
            if (c == '*' && i + 1 < p.length() && p.charAt(i + 1) == '*') {
                if (i + 2 < p.length() && p.charAt(i + 2) == '/') {
                    sb.append("(?:.*/)?");
                    i += 2;
                } else {
                    sb.append(".*");
                    i++;
                }
            } else if (c == '*') {
                sb.append("[^/]*");
            } else if (c == '?') {
                sb.append("[^/]");
            } else if (".+^$()|[]{}".indexOf(c) >= 0) {
                sb.append('\\').append(c);
            } else {
                sb.append(c);
            }
        }
        sb.append("$");
        return Pattern.compile(sb.toString());
    }
}

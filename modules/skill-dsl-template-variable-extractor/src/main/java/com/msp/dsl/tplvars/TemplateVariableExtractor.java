package com.msp.dsl.tplvars;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pure Java 21 extractor for template placeholder variable names ({{var}}, ${var}, {var}).
 */
public final class TemplateVariableExtractor {

    private static final Pattern MUSTACHE = Pattern.compile("\\{\\{\\s*([a-zA-Z_][a-zA-Z0-9_.-]*)\\s*}}");
    private static final Pattern DOLLAR = Pattern.compile("\\$\\{\\s*([a-zA-Z_][a-zA-Z0-9_.-]*)(?::-[^}]*)?\\s*}");
    private static final Pattern BRACE = Pattern.compile("(?<!\\$|\\{)\\{\\s*([a-zA-Z_][a-zA-Z0-9_.-]*)\\s*}(?!})");

    private TemplateVariableExtractor() {
    }

    public static List<String> extractAll(String template) {
        Objects.requireNonNull(template, "template must not be null");
        Set<String> vars = new LinkedHashSet<>();
        collect(MUSTACHE, template, vars);
        collect(DOLLAR, template, vars);
        collect(BRACE, template, vars);
        return List.copyOf(vars);
    }

    public static List<String> findMissing(String template, Set<String> providedKeys) {
        Objects.requireNonNull(providedKeys, "providedKeys must not be null");
        return extractAll(template).stream()
                .filter(v -> !providedKeys.contains(v))
                .toList();
    }

    private static void collect(Pattern p, String text, Set<String> out) {
        Matcher m = p.matcher(text);
        while (m.find()) {
            out.add(m.group(1));
        }
    }
}

package com.msp.test.fixtureloader;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Loads UTF-8 JSON/YAML/text test fixtures from the classpath and substitutes {@code {{key}}}
 * template variables with optional strict missing-variable checking.
 */
public final class FixtureTemplateLoader {

    private static final Pattern PLACEHOLDER = Pattern.compile("\\{\\{\\s*([A-Za-z0-9_.-]+)\\s*}}");

    private FixtureTemplateLoader() {}

    public static String loadResource(ClassLoader classLoader, String resourcePath, Map<String, ?> variables, boolean strict) {
        Objects.requireNonNull(resourcePath, "resourcePath cannot be null");
        ClassLoader cl = classLoader != null ? classLoader : Thread.currentThread().getContextClassLoader();
        String normalized = resourcePath.startsWith("/") ? resourcePath.substring(1) : resourcePath;
        try (InputStream in = cl.getResourceAsStream(normalized)) {
            if (in == null) {
                throw new IllegalArgumentException("Classpath fixture not found: " + resourcePath);
            }
            String raw = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            return interpolate(raw, variables, strict);
        } catch (IOException e) {
            throw new IllegalStateException("Failed to read fixture: " + resourcePath, e);
        }
    }

    public static String interpolate(String template, Map<String, ?> variables, boolean strict) {
        Objects.requireNonNull(template, "template cannot be null");
        Map<String, ?> vars = variables == null ? Map.of() : variables;
        Matcher m = PLACEHOLDER.matcher(template);
        StringBuilder sb = new StringBuilder();
        while (m.find()) {
            String key = m.group(1);
            if (!vars.containsKey(key)) {
                if (strict) {
                    throw new IllegalArgumentException("Missing fixture template variable: " + key);
                }
                m.appendReplacement(sb, Matcher.quoteReplacement(m.group(0)));
            } else {
                Object val = vars.get(key);
                m.appendReplacement(sb, Matcher.quoteReplacement(val == null ? "" : val.toString()));
            }
        }
        m.appendTail(sb);
        return sb.toString();
    }
}

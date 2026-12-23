package com.msp.text.grok;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Logstash Grok-style named pattern compiler and structured log line extractor.
 */
public final class LogGrokPatternMatcher {

    private static final Pattern GROK_TOKEN = Pattern.compile("%\\{([A-Z0-9_]+)(?::([a-zA-Z0-9_]+))?\\}");

    private static final Map<String, String> BUILTIN_PATTERNS = Map.of(
            "INT", "(?:[+-]?(?:[0-9]+))",
            "NUMBER", "(?:[+-]?(?:[0-9]+(?:\\.[0-9]+)?))",
            "WORD", "\\b\\w+\\b",
            "NOTSPACE", "\\S+",
            "DATA", ".*?",
            "GREEDYDATA", ".*",
            "IP", "(?:\\d{1,3}\\.){3}\\d{1,3}",
            "LOGLEVEL", "(?:TRACE|DEBUG|INFO|WARN|WARNING|ERROR|FATAL)",
            "TIMESTAMP_ISO8601", "\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}(?:\\.\\d+)?(?:Z|[+-]\\d{2}:?\\d{2})?"
    );

    private final Pattern compiled;
    private final List<String> fieldNames;

    private LogGrokPatternMatcher(Pattern compiled, List<String> fieldNames) {
        this.compiled = compiled;
        this.fieldNames = List.copyOf(fieldNames);
    }

    public static LogGrokPatternMatcher compile(String grokExpression) {
        return compile(grokExpression, Map.of());
    }

    public static LogGrokPatternMatcher compile(String grokExpression, Map<String, String> customPatterns) {
        Objects.requireNonNull(grokExpression, "grokExpression must not be null");
        Map<String, String> dict = new LinkedHashMap<>(BUILTIN_PATTERNS);
        if (customPatterns != null) dict.putAll(customPatterns);

        List<String> fields = new ArrayList<>();
        Matcher m = GROK_TOKEN.matcher(grokExpression);
        StringBuilder regex = new StringBuilder();
        int last = 0;
        while (m.find()) {
            regex.append(grokExpression, last, m.start());
            String patternName = m.group(1);
            String semanticName = m.group(2);
            String subRegex = dict.get(patternName);
            if (subRegex == null) {
                throw new IllegalArgumentException("Unknown Grok pattern: " + patternName);
            }
            if (semanticName != null) {
                fields.add(semanticName);
                regex.append("(?<").append(semanticName).append('>').append(subRegex).append(')');
            } else {
                regex.append("(?:").append(subRegex).append(')');
            }
            last = m.end();
        }
        regex.append(grokExpression.substring(last));
        return new LogGrokPatternMatcher(Pattern.compile(regex.toString()), fields);
    }

    public Optional<Map<String, String>> match(String line) {
        if (line == null) return Optional.empty();
        Matcher m = compiled.matcher(line);
        if (!m.matches()) return Optional.empty();
        Map<String, String> out = new LinkedHashMap<>();
        for (String name : fieldNames) {
            out.put(name, m.group(name));
        }
        return Optional.of(Collections.unmodifiableMap(out));
    }
}

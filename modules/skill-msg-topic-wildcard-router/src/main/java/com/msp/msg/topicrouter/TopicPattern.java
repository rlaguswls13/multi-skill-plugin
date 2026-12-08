package com.msp.msg.topicrouter;

import java.util.List;
import java.util.Objects;

/**
 * Compiled hierarchical topic wildcard pattern supporting AMQP/MQTT semantics:
 * <ul>
 *   <li>{@code *} matches exactly one segment</li>
 *   <li>{@code #} matches zero or more segments (anywhere in the pattern)</li>
 * </ul>
 */
public final class TopicPattern {

    public static final char DEFAULT_DELIMITER = '.';

    private final String rawPattern;
    private final char delimiter;
    private final List<String> patternSegments;

    public TopicPattern(String pattern) {
        this(pattern, DEFAULT_DELIMITER);
    }

    public TopicPattern(String pattern, char delimiter) {
        this.rawPattern = pattern;
        this.delimiter = delimiter;
        this.patternSegments = splitAndValidate(pattern, delimiter, "pattern");
    }

    public String rawPattern() {
        return rawPattern;
    }

    public char delimiter() {
        return delimiter;
    }

    /**
     * Checks whether the given concrete topic matches this wildcard pattern.
     */
    public boolean matches(String topic) {
        List<String> topicSegments = splitAndValidate(topic, delimiter, "topic");
        for (String seg : topicSegments) {
            if ("*".equals(seg) || "#".equals(seg)) {
                throw new IllegalArgumentException("Published topic must not contain wildcards: " + topic);
            }
        }
        return matchSegments(patternSegments, topicSegments);
    }

    private static boolean matchSegments(List<String> pat, List<String> top) {
        int m = pat.size();
        int n = top.size();
        // dp[i][j] = whether pat[0..i) matches top[0..j)
        boolean[][] dp = new boolean[m + 1][n + 1];
        dp[0][0] = true;

        for (int i = 1; i <= m; i++) {
            if ("#".equals(pat.get(i - 1))) {
                dp[i][0] = dp[i - 1][0];
            }
        }

        for (int i = 1; i <= m; i++) {
            String p = pat.get(i - 1);
            for (int j = 1; j <= n; j++) {
                if ("#".equals(p)) {
                    // '#' matches 0 segments (dp[i-1][j]) or 1+ segments (dp[i][j-1])
                    dp[i][j] = dp[i - 1][j] || dp[i][j - 1];
                } else if ("*".equals(p) || p.equals(top.get(j - 1))) {
                    dp[i][j] = dp[i - 1][j - 1];
                }
            }
        }
        return dp[m][n];
    }

    static List<String> splitAndValidate(String value, char delimiter, String label) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Topic " + label + " must not be null or blank");
        }
        String[] parts = value.split(java.util.regex.Pattern.quote(String.valueOf(delimiter)), -1);
        for (String part : parts) {
            if (part.isEmpty()) {
                throw new IllegalArgumentException(
                        "Topic " + label + " must not contain empty segments: '" + value + "'");
            }
        }
        return List.of(parts);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof TopicPattern that)) return false;
        return delimiter == that.delimiter && rawPattern.equals(that.rawPattern);
    }

    @Override
    public int hashCode() {
        return Objects.hash(rawPattern, delimiter);
    }

    @Override
    public String toString() {
        return rawPattern;
    }
}

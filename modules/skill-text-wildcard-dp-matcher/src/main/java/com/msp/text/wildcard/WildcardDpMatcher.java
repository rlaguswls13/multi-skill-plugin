package com.msp.text.wildcard;

import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * ReDoS-safe O(N*M) dynamic programming wildcard matcher supporting '*', '?', and case options (Pure Java 21).
 */
public final class WildcardDpMatcher {

    private WildcardDpMatcher() {
    }

    public static boolean matches(String text, String pattern) {
        return matches(text, pattern, true);
    }

    public static boolean matches(String text, String pattern, boolean caseSensitive) {
        Objects.requireNonNull(text, "text");
        Objects.requireNonNull(pattern, "pattern");
        String t = caseSensitive ? text : text.toLowerCase(Locale.ROOT);
        String p = caseSensitive ? pattern : pattern.toLowerCase(Locale.ROOT);

        int n = t.length();
        int m = p.length();
        boolean[] prev = new boolean[m + 1];
        boolean[] curr = new boolean[m + 1];
        prev[0] = true;
        for (int j = 1; j <= m; j++) {
            if (p.charAt(j - 1) == '*') {
                prev[j] = prev[j - 1];
            }
        }

        for (int i = 1; i <= n; i++) {
            curr[0] = false;
            char tc = t.charAt(i - 1);
            for (int j = 1; j <= m; j++) {
                char pc = p.charAt(j - 1);
                if (pc == '*') {
                    curr[j] = curr[j - 1] || prev[j];
                } else if (pc == '?' || pc == tc) {
                    curr[j] = prev[j - 1];
                } else {
                    curr[j] = false;
                }
            }
            boolean[] tmp = prev;
            prev = curr;
            curr = tmp;
        }
        return prev[m];
    }

    public static List<String> filter(List<String> candidates, String pattern, boolean caseSensitive) {
        Objects.requireNonNull(candidates, "candidates");
        return candidates.stream().filter(s -> matches(s, pattern, caseSensitive)).toList();
    }
}

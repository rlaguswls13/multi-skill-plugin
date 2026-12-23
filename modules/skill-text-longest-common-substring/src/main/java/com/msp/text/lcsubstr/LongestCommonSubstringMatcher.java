package com.msp.text.lcsubstr;

/**
 * Pure Java 21 space-optimized dynamic programming Longest Common Substring (LCS) matcher.
 */
public final class LongestCommonSubstringMatcher {

    public record MatchResult(String substring, int startInA, int startInB, int length) {}

    private LongestCommonSubstringMatcher() {}

    public static MatchResult find(String a, String b) {
        if (a == null || b == null || a.isEmpty() || b.isEmpty()) {
            return new MatchResult("", -1, -1, 0);
        }
        int m = a.length(), n = b.length();
        int[] prev = new int[n + 1];
        int[] curr = new int[n + 1];
        int bestLen = 0, endA = -1, endB = -1;

        for (int i = 1; i <= m; i++) {
            char ca = a.charAt(i - 1);
            for (int j = 1; j <= n; j++) {
                if (ca == b.charAt(j - 1)) {
                    int len = prev[j - 1] + 1;
                    curr[j] = len;
                    if (len > bestLen) {
                        bestLen = len;
                        endA = i;
                        endB = j;
                    }
                } else {
                    curr[j] = 0;
                }
            }
            int[] tmp = prev; prev = curr; curr = tmp;
        }
        if (bestLen == 0) return new MatchResult("", -1, -1, 0);
        int startA = endA - bestLen;
        int startB = endB - bestLen;
        return new MatchResult(a.substring(startA, endA), startA, startB, bestLen);
    }

    public static double similarityRatio(String a, String b) {
        if ((a == null || a.isEmpty()) && (b == null || b.isEmpty())) return 1.0;
        if (a == null || b == null || a.isEmpty() || b.isEmpty()) return 0.0;
        return (2.0 * find(a, b).length()) / (a.length() + b.length());
    }
}

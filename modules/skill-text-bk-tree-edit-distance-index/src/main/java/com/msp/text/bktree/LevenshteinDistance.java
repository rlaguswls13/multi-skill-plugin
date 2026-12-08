package com.msp.text.bktree;

/**
 * Pure Java 21 Levenshtein edit distance calculator using space-optimized {@code O(min(m, n))} DP.
 */
public final class LevenshteinDistance {

    private LevenshteinDistance() {
    }

    /**
     * Computes the Levenshtein edit distance (insertions, deletions, substitutions) between {@code a} and {@code b}.
     */
    public static int compute(String a, String b) {
        if (a == null || b == null) {
            throw new IllegalArgumentException("Input strings must not be null");
        }
        if (a.equals(b)) {
            return 0;
        }
        int lenA = a.length();
        int lenB = b.length();
        if (lenA == 0) {
            return lenB;
        }
        if (lenB == 0) {
            return lenA;
        }

        // Ensure 'shorter' is the shorter string to minimize memory allocation
        String shorter = lenA <= lenB ? a : b;
        String longer = lenA <= lenB ? b : a;
        int m = shorter.length();
        int n = longer.length();

        int[] prev = new int[m + 1];
        int[] curr = new int[m + 1];

        for (int j = 0; j <= m; j++) {
            prev[j] = j;
        }

        for (int i = 1; i <= n; i++) {
            curr[0] = i;
            char cLong = longer.charAt(i - 1);
            for (int j = 1; j <= m; j++) {
                int cost = (cLong == shorter.charAt(j - 1)) ? 0 : 1;
                int delete = prev[j] + 1;
                int insert = curr[j - 1] + 1;
                int replace = prev[j - 1] + cost;
                curr[j] = Math.min(Math.min(delete, insert), replace);
            }
            int[] tmp = prev;
            prev = curr;
            curr = tmp;
        }
        return prev[m];
    }
}

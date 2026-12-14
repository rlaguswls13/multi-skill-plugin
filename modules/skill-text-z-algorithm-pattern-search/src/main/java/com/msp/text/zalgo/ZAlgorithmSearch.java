package com.msp.text.zalgo;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Linear-time O(N + M) Z-Algorithm array builder and all-occurrences pattern searcher (Pure Java 21).
 */
public final class ZAlgorithmSearch {

    private ZAlgorithmSearch() {
    }

    public static int[] computeZArray(String s) {
        Objects.requireNonNull(s, "s");
        int n = s.length();
        int[] z = new int[n];
        if (n == 0) return z;
        int l = 0, r = 0;
        for (int i = 1; i < n; i++) {
            if (i <= r) {
                z[i] = Math.min(r - i + 1, z[i - l]);
            }
            while (i + z[i] < n && s.charAt(z[i]) == s.charAt(i + z[i])) {
                z[i]++;
            }
            if (i + z[i] - 1 > r) {
                l = i;
                r = i + z[i] - 1;
            }
        }
        return z;
    }

    public static List<Integer> findAll(String text, String pattern) {
        Objects.requireNonNull(text, "text");
        Objects.requireNonNull(pattern, "pattern");
        if (pattern.isEmpty() || pattern.length() > text.length()) {
            return List.of();
        }
        String combined = pattern + '\u0000' + text;
        int[] z = computeZArray(combined);
        int m = pattern.length();
        List<Integer> positions = new ArrayList<>();
        for (int i = m + 1; i < combined.length(); i++) {
            if (z[i] == m) {
                positions.add(i - m - 1);
            }
        }
        return List.copyOf(positions);
    }

    public static int countOccurrences(String text, String pattern) {
        return findAll(text, pattern).size();
    }
}

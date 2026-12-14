package com.msp.text.manacher;

import java.util.Objects;

/**
 * Linear-time O(N) Manacher algorithm for longest palindromic substring and total palindrome count (Pure Java 21).
 */
public final class ManacherPalindromeFinder {

    public record PalindromeSpan(int startIndex, int endExclusive, String text) {
        public int length() {
            return endExclusive - startIndex;
        }
    }

    private ManacherPalindromeFinder() {
    }

    public static PalindromeSpan longestPalindrome(String s) {
        Objects.requireNonNull(s, "s");
        if (s.isEmpty()) {
            return new PalindromeSpan(0, 0, "");
        }
        int[] p = computeRadii(s);
        int bestLen = 0;
        int bestCenter = 0;
        for (int i = 1; i < p.length - 1; i++) {
            if (p[i] > bestLen) {
                bestLen = p[i];
                bestCenter = i;
            }
        }
        int start = (bestCenter - bestLen) / 2;
        return new PalindromeSpan(start, start + bestLen, s.substring(start, start + bestLen));
    }

    public static long countPalindromicSubstrings(String s) {
        Objects.requireNonNull(s, "s");
        if (s.isEmpty()) return 0L;
        int[] p = computeRadii(s);
        long total = 0;
        for (int i = 1; i < p.length - 1; i++) {
            total += (p[i] + 1) / 2;
        }
        return total;
    }

    public static boolean isPalindrome(String s) {
        Objects.requireNonNull(s, "s");
        return longestPalindrome(s).length() == s.length();
    }

    private static int[] computeRadii(String s) {
        char[] t = new char[s.length() * 2 + 3];
        t[0] = '^';
        t[1] = '#';
        for (int i = 0; i < s.length(); i++) {
            t[2 * i + 2] = s.charAt(i);
            t[2 * i + 3] = '#';
        }
        t[t.length - 1] = '$';

        int[] p = new int[t.length];
        int center = 0, right = 0;
        for (int i = 1; i < t.length - 1; i++) {
            int mirror = 2 * center - i;
            if (i < right) {
                p[i] = Math.min(right - i, p[mirror]);
            }
            while (t[i + 1 + p[i]] == t[i - 1 - p[i]]) {
                p[i]++;
            }
            if (i + p[i] > right) {
                center = i;
                right = i + p[i];
            }
        }
        return p;
    }
}

package com.msp.text.stemmer;

import java.util.Locale;
import java.util.Objects;

/**
 * Pure Java 21 implementation of Martin Porter's English stemming algorithm (Steps 1–5)
 * for search indexing and text normalization.
 */
public final class PorterStemmerEnglish {

    private PorterStemmerEnglish() {}

    public static String stem(String word) {
        Objects.requireNonNull(word, "word");
        String w = word.trim().toLowerCase(Locale.ROOT);
        if (w.length() <= 2) return w;

        // Step 1a
        if (w.endsWith("sses")) w = w.substring(0, w.length() - 2);
        else if (w.endsWith("ies")) w = w.substring(0, w.length() - 2);
        else if (!w.endsWith("ss") && w.endsWith("s")) w = w.substring(0, w.length() - 1);

        // Step 1b
        boolean step1bExtra = false;
        if (w.endsWith("eed")) {
            String stem = w.substring(0, w.length() - 3);
            if (measure(stem) > 0) w = w.substring(0, w.length() - 1);
        } else if (w.endsWith("ed")) {
            String stem = w.substring(0, w.length() - 2);
            if (containsVowel(stem)) { w = stem; step1bExtra = true; }
        } else if (w.endsWith("ing")) {
            String stem = w.substring(0, w.length() - 3);
            if (containsVowel(stem)) { w = stem; step1bExtra = true; }
        }
        if (step1bExtra) {
            if (w.endsWith("at") || w.endsWith("bl") || w.endsWith("iz")) w = w + "e";
            else if (endsWithDoubleConsonant(w) && !w.endsWith("l") && !w.endsWith("s") && !w.endsWith("z")) {
                w = w.substring(0, w.length() - 1);
            } else if (measure(w) == 1 && endsWithCvc(w)) {
                w = w + "e";
            }
        }

        // Step 1c
        if (w.endsWith("y") && containsVowel(w.substring(0, w.length() - 1))) {
            w = w.substring(0, w.length() - 1) + "i";
        }

        // Step 2 (common suffixes)
        String[][] step2 = {
                {"ational", "ate"}, {"tional", "tion"}, {"ization", "ize"}, {"ation", "ate"},
                {"ator", "ate"}, {"iveness", "ive"}, {"fulness", "ful"}, {"ousness", "ous"},
                {"aliti", "al"}, {"iviti", "ive"}, {"biliti", "ble"}
        };
        for (String[] pair : step2) {
            if (w.endsWith(pair[0])) {
                String stem = w.substring(0, w.length() - pair[0].length());
                if (measure(stem) > 0) w = stem + pair[1];
                break;
            }
        }

        // Step 3
        String[][] step3 = {
                {"icate", "ic"}, {"ative", ""}, {"alize", "al"}, {"iciti", "ic"},
                {"ical", "ic"}, {"ful", ""}, {"ness", ""}
        };
        for (String[] pair : step3) {
            if (w.endsWith(pair[0])) {
                String stem = w.substring(0, w.length() - pair[0].length());
                if (measure(stem) > 0) w = stem + pair[1];
                break;
            }
        }

        // Step 5a
        if (w.endsWith("e")) {
            String stem = w.substring(0, w.length() - 1);
            int m = measure(stem);
            if (m > 1 || (m == 1 && !endsWithCvc(stem))) w = stem;
        }
        return w;
    }

    private static boolean isConsonant(String s, int i) {
        char c = s.charAt(i);
        return switch (c) {
            case 'a', 'e', 'i', 'o', 'u' -> false;
            case 'y' -> i == 0 || !isConsonant(s, i - 1);
            default -> true;
        };
    }

    private static int measure(String s) {
        int m = 0;
        int i = 0;
        int n = s.length();
        while (i < n && isConsonant(s, i)) i++;
        while (i < n) {
            while (i < n && !isConsonant(s, i)) i++;
            if (i >= n) break;
            m++;
            while (i < n && isConsonant(s, i)) i++;
        }
        return m;
    }

    private static boolean containsVowel(String s) {
        for (int i = 0; i < s.length(); i++) {
            if (!isConsonant(s, i)) return true;
        }
        return false;
    }

    private static boolean endsWithDoubleConsonant(String s) {
        int n = s.length();
        return n >= 2 && s.charAt(n - 1) == s.charAt(n - 2) && isConsonant(s, n - 1);
    }

    private static boolean endsWithCvc(String s) {
        int n = s.length();
        if (n < 3) return false;
        char last = s.charAt(n - 1);
        if (last == 'w' || last == 'x' || last == 'y') return false;
        return isConsonant(s, n - 3) && !isConsonant(s, n - 2) && isConsonant(s, n - 1);
    }
}

package com.msp.val.pwdpattern;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Guards against weak keyboard walks (qwerty/asdf/12345), alphabetical sequences, and repeated chars.
 */
public final class KeyboardPatternPasswordGuard {

    private static final List<String> SEQUENCES = List.of(
            "qwertyuiop",
            "asdfghjkl",
            "zxcvbnm",
            "1234567890",
            "abcdefghijklmnopqrstuvwxyz"
    );

    public record CheckResult(boolean safe, List<String> detectedPatterns) {
    }

    private KeyboardPatternPasswordGuard() {
    }

    public static CheckResult check(String password, int minSequenceLen) {
        if (minSequenceLen < 3) throw new IllegalArgumentException("minSequenceLen must be >= 3");
        if (password == null || password.isEmpty()) {
            return new CheckResult(false, List.of("EMPTY"));
        }
        String lower = password.toLowerCase(Locale.ROOT);
        List<String> found = new ArrayList<>();

        for (String seq : SEQUENCES) {
            String rev = new StringBuilder(seq).reverse().toString();
            for (int i = 0; i <= seq.length() - minSequenceLen; i++) {
                String sub = seq.substring(i, i + minSequenceLen);
                if (lower.contains(sub)) {
                    found.add("SEQUENCE:" + sub);
                    break;
                }
                String rsub = rev.substring(i, i + minSequenceLen);
                if (lower.contains(rsub)) {
                    found.add("REVERSE_SEQUENCE:" + rsub);
                    break;
                }
            }
        }

        int run = 1;
        for (int i = 1; i < lower.length(); i++) {
            if (lower.charAt(i) == lower.charAt(i - 1)) {
                run++;
                if (run >= minSequenceLen) {
                    found.add("REPEATED_CHAR:" + lower.charAt(i));
                    break;
                }
            } else {
                run = 1;
            }
        }
        return new CheckResult(found.isEmpty(), List.copyOf(found));
    }
}

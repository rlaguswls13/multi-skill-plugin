package com.msp.val.secid;

import java.util.Locale;

/**
 * Financial security identifier validator for ISIN (ISO 6166), CUSIP (9-char), and SEDOL (7-char) (Pure Java 21).
 */
public final class SecurityIdValidator {

    private static final int[] SEDOL_WEIGHTS = {1, 3, 1, 7, 3, 9, 1};

    private SecurityIdValidator() {
    }

    /** Validates 12-char ISO 6166 ISIN (2-letter country + 9-char NSIN + Luhn check digit). */
    public static boolean isValidIsin(String raw) {
        if (raw == null) return false;
        String s = raw.trim().toUpperCase(Locale.ROOT);
        if (s.length() != 12) return false;
        if (!isAsciiLetter(s.charAt(0)) || !isAsciiLetter(s.charAt(1))) return false;
        if (!Character.isDigit(s.charAt(11))) return false;

        StringBuilder expanded = new StringBuilder(24);
        for (int i = 0; i < 12; i++) {
            char c = s.charAt(i);
            if (c >= '0' && c <= '9') expanded.append(c);
            else if (c >= 'A' && c <= 'Z') expanded.append(c - 'A' + 10);
            else return false;
        }
        int sum = 0;
        boolean dbl = false;
        for (int i = expanded.length() - 1; i >= 0; i--) {
            int d = expanded.charAt(i) - '0';
            if (dbl) {
                d *= 2;
                if (d > 9) d -= 9;
            }
            sum += d;
            dbl = !dbl;
        }
        return sum % 10 == 0;
    }

    /** Validates 9-char CUSIP using Modulus 10 Double Add Double. */
    public static boolean isValidCusip(String raw) {
        if (raw == null) return false;
        String s = raw.trim().toUpperCase(Locale.ROOT);
        if (s.length() != 9 || !Character.isDigit(s.charAt(8))) return false;
        int sum = 0;
        for (int i = 0; i < 8; i++) {
            int v = cusipCharValue(s.charAt(i));
            if (v < 0) return false;
            if (i % 2 == 1) v *= 2;
            sum += (v / 10) + (v % 10);
        }
        int expected = (10 - (sum % 10)) % 10;
        return expected == (s.charAt(8) - '0');
    }

    /** Validates 7-char UK SEDOL (vowels forbidden, weighted mod-10). */
    public static boolean isValidSedol(String raw) {
        if (raw == null) return false;
        String s = raw.trim().toUpperCase(Locale.ROOT);
        if (s.length() != 7 || !Character.isDigit(s.charAt(6))) return false;
        int sum = 0;
        for (int i = 0; i < 7; i++) {
            char c = s.charAt(i);
            if (c == 'A' || c == 'E' || c == 'I' || c == 'O' || c == 'U') return false;
            int v;
            if (c >= '0' && c <= '9') v = c - '0';
            else if (c >= 'A' && c <= 'Z') v = c - 'A' + 10;
            else return false;
            sum += v * SEDOL_WEIGHTS[i];
        }
        return sum % 10 == 0;
    }

    private static int cusipCharValue(char c) {
        if (c >= '0' && c <= '9') return c - '0';
        if (c >= 'A' && c <= 'Z') return c - 'A' + 10;
        if (c == '*') return 36;
        if (c == '@') return 37;
        if (c == '#') return 38;
        return -1;
    }

    private static boolean isAsciiLetter(char c) {
        return c >= 'A' && c <= 'Z';
    }
}

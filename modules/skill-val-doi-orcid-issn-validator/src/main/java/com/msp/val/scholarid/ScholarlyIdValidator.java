package com.msp.val.scholarid;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Academic &amp; scholarly identifier validator for ORCID (ISO 7064 Mod 11-2), ISSN (mod-11), and DOI (Pure Java 21).
 */
public final class ScholarlyIdValidator {

    private static final Pattern DOI_PATTERN = Pattern.compile("^10\\.\\d{4,9}/[-._;()/:A-Za-z0-9]+$");

    private ScholarlyIdValidator() {
    }

    /** Validates 16-char ORCID (with or without hyphens) using ISO 7064 Mod 11-2 check digit. */
    public static boolean isValidOrcid(String raw) {
        if (raw == null) return false;
        String s = raw.trim().replace("-", "").toUpperCase(Locale.ROOT);
        if (s.length() != 16) return false;
        int total = 0;
        for (int i = 0; i < 15; i++) {
            char c = s.charAt(i);
            if (c < '0' || c > '9') return false;
            total = (total + (c - '0')) * 2;
        }
        int rem = total % 11;
        int result = (12 - rem) % 11;
        char expected = result == 10 ? 'X' : (char) ('0' + result);
        return s.charAt(15) == expected;
    }

    /** Validates 8-char ISSN (with or without hyphen) using weighted mod-11 check digit. */
    public static boolean isValidIssn(String raw) {
        if (raw == null) return false;
        String s = raw.trim().replace("-", "").toUpperCase(Locale.ROOT);
        if (s.length() != 8) return false;
        int sum = 0;
        for (int i = 0; i < 7; i++) {
            char c = s.charAt(i);
            if (c < '0' || c > '9') return false;
            sum += (c - '0') * (8 - i);
        }
        char last = s.charAt(7);
        int checkVal = (last == 'X') ? 10 : (last >= '0' && last <= '9' ? last - '0' : -1);
        if (checkVal < 0) return false;
        return (sum + checkVal) % 11 == 0;
    }

    /** Validates DOI syntax (accepts optional https://doi.org/ or doi: prefix). */
    public static boolean isValidDoi(String raw) {
        if (raw == null) return false;
        String s = raw.trim();
        if (s.startsWith("https://doi.org/")) s = s.substring("https://doi.org/".length());
        else if (s.startsWith("http://dx.doi.org/")) s = s.substring("http://dx.doi.org/".length());
        else if (s.startsWith("doi:")) s = s.substring(4).trim();
        return DOI_PATTERN.matcher(s).matches();
    }
}

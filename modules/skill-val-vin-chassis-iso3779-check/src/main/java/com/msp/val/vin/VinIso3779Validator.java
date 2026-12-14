package com.msp.val.vin;

import java.util.Locale;

/**
 * ISO 3779 / North American 17-character Vehicle Identification Number (VIN) validator with mod-11 check digit verification (Pure Java 21).
 */
public final class VinIso3779Validator {

    public record VinInfo(String vin, String wmi, String vds, String vis, char checkDigit, char modelYearCode) {
    }

    private static final int[] WEIGHTS = {8, 7, 6, 5, 4, 3, 2, 10, 0, 9, 8, 7, 6, 5, 4, 3, 2};

    private VinIso3779Validator() {
    }

    public static boolean isValid(String rawVin) {
        if (rawVin == null) return false;
        String vin = rawVin.trim().toUpperCase(Locale.ROOT);
        if (vin.length() != 17) return false;
        int sum = 0;
        for (int i = 0; i < 17; i++) {
            char c = vin.charAt(i);
            int val = transliterate(c);
            if (val < 0) return false;
            sum += val * WEIGHTS[i];
        }
        int rem = sum % 11;
        char expected = rem == 10 ? 'X' : (char) ('0' + rem);
        return vin.charAt(8) == expected;
    }

    public static VinInfo parse(String rawVin) {
        if (!isValid(rawVin)) {
            throw new IllegalArgumentException("Invalid VIN: " + rawVin);
        }
        String vin = rawVin.trim().toUpperCase(Locale.ROOT);
        return new VinInfo(vin, vin.substring(0, 3), vin.substring(3, 9), vin.substring(9, 17),
                vin.charAt(8), vin.charAt(9));
    }

    public static char computeCheckDigit(String vin17WithPlaceholder) {
        if (vin17WithPlaceholder == null || vin17WithPlaceholder.length() != 17) {
            throw new IllegalArgumentException("VIN must be 17 chars");
        }
        String vin = vin17WithPlaceholder.toUpperCase(Locale.ROOT);
        int sum = 0;
        for (int i = 0; i < 17; i++) {
            if (i == 8) continue;
            int val = transliterate(vin.charAt(i));
            if (val < 0) throw new IllegalArgumentException("Illegal VIN char at " + i);
            sum += val * WEIGHTS[i];
        }
        int rem = sum % 11;
        return rem == 10 ? 'X' : (char) ('0' + rem);
    }

    private static int transliterate(char c) {
        if (c >= '0' && c <= '9') return c - '0';
        return switch (c) {
            case 'A', 'J' -> 1;
            case 'B', 'K', 'S' -> 2;
            case 'C', 'L', 'T' -> 3;
            case 'D', 'M', 'U' -> 4;
            case 'E', 'N', 'V' -> 5;
            case 'F', 'W' -> 6;
            case 'G', 'P', 'X' -> 7;
            case 'H', 'Y' -> 8;
            case 'R', 'Z' -> 9;
            default -> -1; // rejects I, O, Q and symbols
        };
    }
}

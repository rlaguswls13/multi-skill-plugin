package com.msp.bin.checkdigit;

/**
 * Pure Java decimal check-digit algorithms: Luhn (ISO/IEC 7812), Verhoeff (D5 dihedral group),
 * and Damm (anti-symmetric quasigroup).
 */
public final class CheckDigitVerifier {

    private static final int[][] VERHOEFF_D = {
            {0,1,2,3,4,5,6,7,8,9}, {1,2,3,4,0,6,7,8,9,5}, {2,3,4,0,1,7,8,9,5,6},
            {3,4,0,1,2,8,9,5,6,7}, {4,0,1,2,3,9,5,6,7,8}, {5,9,8,7,6,0,4,3,2,1},
            {6,5,9,8,7,1,0,4,3,2}, {7,6,5,9,8,2,1,0,4,3}, {8,7,6,5,9,3,2,1,0,4},
            {9,8,7,6,5,4,3,2,1,0}
    };
    private static final int[][] VERHOEFF_P = {
            {0,1,2,3,4,5,6,7,8,9}, {1,5,7,6,2,8,3,0,9,4}, {5,8,0,3,7,9,6,1,4,2},
            {8,9,1,6,0,4,3,5,2,7}, {9,4,5,3,1,2,6,8,7,0}, {4,2,8,6,5,7,3,9,0,1},
            {2,7,9,3,8,0,6,4,1,5}, {7,0,4,6,9,1,3,2,5,8}
    };
    private static final int[] VERHOEFF_INV = {0,4,3,2,1,5,6,7,8,9};

    private static final int[][] DAMM_TABLE = {
            {0,3,1,7,5,9,8,6,4,2}, {7,0,9,2,1,5,4,8,6,3}, {4,2,0,6,8,7,1,3,5,9},
            {1,7,5,0,9,8,3,4,2,6}, {6,1,2,3,0,4,5,9,7,8}, {3,6,7,4,2,0,9,5,8,1},
            {5,8,6,9,7,2,0,1,3,4}, {8,9,4,5,3,6,2,0,1,7}, {9,4,3,8,6,1,7,2,0,5},
            {2,5,8,1,4,3,6,7,9,0}
    };

    private CheckDigitVerifier() {
    }

    public static int computeLuhnCheckDigit(String digits) {
        validateDigits(digits);
        int sum = 0;
        boolean dbl = true;
        for (int i = digits.length() - 1; i >= 0; i--) {
            int d = digits.charAt(i) - '0';
            if (dbl) {
                d *= 2;
                if (d > 9) d -= 9;
            }
            sum += d;
            dbl = !dbl;
        }
        return (10 - (sum % 10)) % 10;
    }

    public static boolean isValidLuhn(String number) {
        if (!isDigits(number)) return false;
        int sum = 0;
        boolean dbl = false;
        for (int i = number.length() - 1; i >= 0; i--) {
            int d = number.charAt(i) - '0';
            if (dbl) {
                d *= 2;
                if (d > 9) d -= 9;
            }
            sum += d;
            dbl = !dbl;
        }
        return sum % 10 == 0;
    }

    public static int computeVerhoeffCheckDigit(String digits) {
        validateDigits(digits);
        int c = 0;
        for (int i = 0; i < digits.length(); i++) {
            int d = digits.charAt(digits.length() - 1 - i) - '0';
            c = VERHOEFF_D[c][VERHOEFF_P[(i + 1) % 8][d]];
        }
        return VERHOEFF_INV[c];
    }

    public static boolean isValidVerhoeff(String number) {
        if (!isDigits(number)) return false;
        int c = 0;
        for (int i = 0; i < number.length(); i++) {
            int d = number.charAt(number.length() - 1 - i) - '0';
            c = VERHOEFF_D[c][VERHOEFF_P[i % 8][d]];
        }
        return c == 0;
    }

    public static int computeDammCheckDigit(String digits) {
        validateDigits(digits);
        int interim = 0;
        for (int i = 0; i < digits.length(); i++) {
            interim = DAMM_TABLE[interim][digits.charAt(i) - '0'];
        }
        return interim;
    }

    public static boolean isValidDamm(String number) {
        if (!isDigits(number)) return false;
        return computeDammCheckDigit(number) == 0;
    }

    private static boolean isDigits(String s) {
        if (s == null || s.isEmpty()) return false;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c < '0' || c > '9') return false;
        }
        return true;
    }

    private static void validateDigits(String digits) {
        if (!isDigits(digits)) {
            throw new IllegalArgumentException("Input must be non-empty ASCII digits");
        }
    }
}

package com.msp.fin.krcorpreg;

/**
 * Korean 13-digit Corporate Registration Number (법인등록번호) checksum validator and formatter.
 */
public final class KrCorporateRegNumberValidator {

    private static final int[] WEIGHTS = {1, 2, 1, 2, 1, 2, 1, 2, 1, 2, 1, 2};

    private KrCorporateRegNumberValidator() {
    }

    public static int computeCheckDigit(String first12Digits) {
        if (first12Digits == null || !first12Digits.matches("\\d{12}")) {
            throw new IllegalArgumentException("Expected 12 digits");
        }
        int sum = 0;
        for (int i = 0; i < 12; i++) {
            sum += (first12Digits.charAt(i) - '0') * WEIGHTS[i];
        }
        int rem = sum % 10;
        return rem == 0 ? 0 : (10 - rem);
    }

    public static boolean isValid(String rawCorpRegNumber) {
        if (rawCorpRegNumber == null) return false;
        String digits = rawCorpRegNumber.replaceAll("[^0-9]", "");
        if (digits.length() != 13) return false;
        return computeCheckDigit(digits.substring(0, 12)) == (digits.charAt(12) - '0');
    }

    public static String formatHyphenated(String rawCorpRegNumber) {
        String digits = rawCorpRegNumber == null ? "" : rawCorpRegNumber.replaceAll("[^0-9]", "");
        if (!isValid(digits)) {
            throw new IllegalArgumentException("Invalid Korean corporate registration number: " + rawCorpRegNumber);
        }
        return digits.substring(0, 6) + "-" + digits.substring(6);
    }
}

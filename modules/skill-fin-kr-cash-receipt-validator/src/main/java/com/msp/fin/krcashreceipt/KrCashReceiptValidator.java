package com.msp.fin.krcashreceipt;

/**
 * Korean Cash Receipt (현금영수증) identifier classifier & validator (mobile phone, business reg, card).
 */
public final class KrCashReceiptValidator {

    public enum IdentifierType {
        MOBILE_PHONE,
        BUSINESS_REG_NUMBER,
        CASH_RECEIPT_CARD,
        INVALID
    }

    public record ValidationResult(boolean valid, IdentifierType type, String normalizedDigits) {
    }

    private static final int[] BIZ_WEIGHTS = {1, 3, 7, 1, 3, 7, 1, 3, 5};

    private KrCashReceiptValidator() {
    }

    public static ValidationResult validate(String rawInput) {
        if (rawInput == null || rawInput.isBlank()) {
            return new ValidationResult(false, IdentifierType.INVALID, "");
        }
        String digits = rawInput.replaceAll("[^0-9]", "");
        if (digits.matches("^01[016789]\\d{7,8}$")) {
            return new ValidationResult(true, IdentifierType.MOBILE_PHONE, digits);
        }
        if (digits.length() == 10 && isValidKoreanBusinessNumber(digits)) {
            return new ValidationResult(true, IdentifierType.BUSINESS_REG_NUMBER, digits);
        }
        if (digits.length() == 18 && digits.startsWith("1544")) {
            return new ValidationResult(true, IdentifierType.CASH_RECEIPT_CARD, digits);
        }
        return new ValidationResult(false, IdentifierType.INVALID, digits);
    }

    public static boolean isValidKoreanBusinessNumber(String digits10) {
        if (digits10 == null || !digits10.matches("\\d{10}")) return false;
        int sum = 0;
        for (int i = 0; i < 9; i++) {
            sum += (digits10.charAt(i) - '0') * BIZ_WEIGHTS[i];
        }
        sum += ((digits10.charAt(8) - '0') * 5) / 10;
        int checkDigit = (10 - (sum % 10)) % 10;
        return checkDigit == (digits10.charAt(9) - '0');
    }
}

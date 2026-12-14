package com.msp.val.gtin;

/**
 * GS1 GTIN-8, UPC-A (GTIN-12), EAN-13, and GTIN-14 barcode check-digit validator &amp; generator (Pure Java 21).
 */
public final class GtinBarcodeValidator {

    public enum Format {
        GTIN_8, UPC_A_12, EAN_13, GTIN_14
    }

    private GtinBarcodeValidator() {
    }

    public static boolean isValid(String raw) {
        String digits = stripSeparators(raw);
        if (digits == null) return false;
        int len = digits.length();
        if (len != 8 && len != 12 && len != 13 && len != 14) return false;
        int expected = computeCheckDigit(digits.substring(0, len - 1));
        return expected == (digits.charAt(len - 1) - '0');
    }

    public static Format detectFormat(String raw) {
        if (!isValid(raw)) throw new IllegalArgumentException("Invalid GTIN barcode: " + raw);
        String digits = stripSeparators(raw);
        return switch (digits.length()) {
            case 8 -> Format.GTIN_8;
            case 12 -> Format.UPC_A_12;
            case 13 -> Format.EAN_13;
            case 14 -> Format.GTIN_14;
            default -> throw new IllegalStateException();
        };
    }

    public static int computeCheckDigit(String bodyWithoutCheck) {
        if (bodyWithoutCheck == null || bodyWithoutCheck.isEmpty()) {
            throw new IllegalArgumentException("body must not be empty");
        }
        int sum = 0;
        boolean weight3 = true;
        for (int i = bodyWithoutCheck.length() - 1; i >= 0; i--) {
            char c = bodyWithoutCheck.charAt(i);
            if (c < '0' || c > '9') throw new IllegalArgumentException("Non-digit: " + c);
            int d = c - '0';
            sum += weight3 ? (d * 3) : d;
            weight3 = !weight3;
        }
        return (10 - (sum % 10)) % 10;
    }

    private static String stripSeparators(String raw) {
        if (raw == null) return null;
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            if (c >= '0' && c <= '9') sb.append(c);
            else if (c != '-' && c != ' ') return null;
        }
        return sb.toString();
    }
}

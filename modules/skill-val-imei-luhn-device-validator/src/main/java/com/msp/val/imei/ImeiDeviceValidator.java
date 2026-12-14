package com.msp.val.imei;

/**
 * 15-digit IMEI (Luhn check digit) and 16-digit IMEISV mobile device identifier validator &amp; parser (Pure Java 21).
 */
public final class ImeiDeviceValidator {

    public record ImeiInfo(String normalized, String tac, String serialNumber, String checkOrSv, boolean imeisv) {
    }

    private ImeiDeviceValidator() {
    }

    public static boolean isValidImei(String raw) {
        String digits = normalize(raw);
        if (digits == null || digits.length() != 15) return false;
        return computeLuhnCheckDigit(digits.substring(0, 14)) == (digits.charAt(14) - '0');
    }

    public static boolean isValidImeisv(String raw) {
        String digits = normalize(raw);
        return digits != null && digits.length() == 16;
    }

    public static ImeiInfo parse(String raw) {
        String digits = normalize(raw);
        if (digits != null && digits.length() == 15 && isValidImei(digits)) {
            return new ImeiInfo(digits, digits.substring(0, 8), digits.substring(8, 14), digits.substring(14), false);
        }
        if (digits != null && digits.length() == 16) {
            return new ImeiInfo(digits, digits.substring(0, 8), digits.substring(8, 14), digits.substring(14), true);
        }
        throw new IllegalArgumentException("Invalid IMEI/IMEISV: " + raw);
    }

    public static int computeLuhnCheckDigit(String first14Digits) {
        if (first14Digits == null || first14Digits.length() != 14) {
            throw new IllegalArgumentException("Expected 14 digits");
        }
        int sum = 0;
        for (int i = 0; i < 14; i++) {
            char c = first14Digits.charAt(i);
            if (c < '0' || c > '9') throw new IllegalArgumentException("Non-digit at " + i);
            int d = c - '0';
            if (i % 2 == 1) {
                d *= 2;
                if (d > 9) d -= 9;
            }
            sum += d;
        }
        return (10 - (sum % 10)) % 10;
    }

    private static String normalize(String raw) {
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

package com.msp.bin.barcode;

import java.util.Objects;

/**
 * Pure Java EAN-13 (95-module) and Code128-B (Mod-103 checksum) 1D barcode bit-pattern
 * and SVG generator.
 */
public final class BarcodeCode128Ean13 {

    private static final String[] L_CODES = {
            "0001101", "0011001", "0010011", "0111101", "0100011",
            "0110001", "0101111", "0111011", "0110111", "0001011"
    };
    private static final String[] G_CODES = {
            "0100111", "0110011", "0011011", "0100001", "0011101",
            "0111001", "0000101", "0010001", "0001001", "0010111"
    };
    private static final String[] R_CODES = {
            "1110010", "1100110", "1101100", "1000010", "1011100",
            "1001110", "1010000", "1000100", "1001000", "1110100"
    };
    private static final String[] FIRST_DIGIT_PARITY = {
            "LLLLLL", "LLGLGG", "LLGGLG", "LLGGGL", "LGLLGG",
            "LGGLLG", "LGGGLL", "LGLGLG", "LGLGGL", "LGGLGL"
    };

    private static final String[] CODE128_PATTERNS = {
            "11011001100","11001101100","11001100110","10010011000","10010001100","10001001100","10011001000","10011000100",
            "10001100100","11001001000","11001000100","11000100100","10110011100","10011011100","10011001110","10111001100",
            "10011101100","10011100110","11001110010","11001011100","11001001110","11011100100","11001110100","11101101110",
            "11101001100","11100101100","11100100110","11101100100","11100110100","11100110010","11011011000","11011000110",
            "11000110110","10100011000","10001011000","10001000110","10110001000","10001101000","10001100010","11010001000",
            "11000101000","11000100010","10110111000","10110001110","10001101110","10111011000","10111000110","10001110110",
            "11101110110","11010001110","11000101110","11011101000","11011100010","11011101110","11101011000","11101000110",
            "11100010110","11101101000","11101100010","11100011010","11101111010","11001000010","11110001010","10100110000",
            "10100001100","10010110000","10010000110","10000101100","10000100110","10110010000","10110000100","10011010000",
            "10011000010","10000110100","10000110010","11000010010","11001010000","11110111010","11000010100","10001111010",
            "10100111100","10010111100","10010011110","10111100100","10011110100","10011110010","11110100100","11110010100",
            "11110010010","11011011110","11011110110","11110110110","10101111000","10100011110","10001011110","10111101000",
            "10111100010","11110101000","11110100010","10111011110","10111101110","11101011110","11110101110","11010000100",
            "11010010000","11010011100","1100011101011"
    };

    private BarcodeCode128Ean13() {}

    public static int computeEan13CheckDigit(String first12Digits) {
        Objects.requireNonNull(first12Digits, "first12Digits cannot be null");
        if (!first12Digits.matches("\\d{12}")) {
            throw new IllegalArgumentException("Expected exactly 12 digits");
        }
        int sum = 0;
        for (int i = 0; i < 12; i++) {
            int d = first12Digits.charAt(i) - '0';
            sum += (i % 2 == 0) ? d : d * 3;
        }
        return (10 - (sum % 10)) % 10;
    }

    public static String encodeEan13(String digits12Or13) {
        Objects.requireNonNull(digits12Or13, "digits cannot be null");
        String full;
        if (digits12Or13.matches("\\d{12}")) {
            full = digits12Or13 + computeEan13CheckDigit(digits12Or13);
        } else if (digits12Or13.matches("\\d{13}")) {
            int expected = computeEan13CheckDigit(digits12Or13.substring(0, 12));
            if (digits12Or13.charAt(12) - '0' != expected) {
                throw new IllegalArgumentException("Invalid EAN-13 check digit");
            }
            full = digits12Or13;
        } else {
            throw new IllegalArgumentException("EAN-13 requires 12 or 13 digits");
        }
        String parity = FIRST_DIGIT_PARITY[full.charAt(0) - '0'];
        StringBuilder bits = new StringBuilder(95);
        bits.append("101");
        for (int i = 1; i <= 6; i++) {
            int d = full.charAt(i) - '0';
            bits.append(parity.charAt(i - 1) == 'L' ? L_CODES[d] : G_CODES[d]);
        }
        bits.append("01010");
        for (int i = 7; i <= 12; i++) {
            bits.append(R_CODES[full.charAt(i) - '0']);
        }
        bits.append("101");
        return bits.toString();
    }

    public static String encodeCode128B(String text) {
        Objects.requireNonNull(text, "text cannot be null");
        if (text.isEmpty()) {
            throw new IllegalArgumentException("Code128B input cannot be empty");
        }
        StringBuilder bits = new StringBuilder();
        bits.append(CODE128_PATTERNS[104]); // Start Code B
        int checksum = 104;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c < 32 || c > 126) {
                throw new IllegalArgumentException("Unsupported Code128B ASCII char: " + (int) c);
            }
            int code = c - 32;
            bits.append(CODE128_PATTERNS[code]);
            checksum += code * (i + 1);
        }
        bits.append(CODE128_PATTERNS[checksum % 103]);
        bits.append(CODE128_PATTERNS[106]); // Stop
        return bits.toString();
    }

    public static String toSvg(String bitPattern, int barWidth, int height) {
        int width = bitPattern.length() * barWidth;
        StringBuilder sb = new StringBuilder();
        sb.append("<svg xmlns=\"http://www.w3.org/2000/svg\" width=\"").append(width).append("\" height=\"").append(height).append("\">");
        sb.append("<rect width=\"100%\" height=\"100%\" fill=\"#fff\"/>");
        for (int i = 0; i < bitPattern.length(); i++) {
            if (bitPattern.charAt(i) == '1') {
                sb.append("<rect x=\"").append(i * barWidth).append("\" y=\"0\" width=\"").append(barWidth)
                        .append("\" height=\"").append(height).append("\" fill=\"#000\"/>");
            }
        }
        sb.append("</svg>");
        return sb.toString();
    }
}

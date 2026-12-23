package com.msp.text.roman;

import java.util.Locale;
import java.util.Objects;

/**
 * Bidirectional canonical Roman numeral ({@code I} to {@code MMMCMXCIX}, 1..3999) codec.
 */
public final class RomanNumeralCodec {

    private static final int[] VALUES = {1000, 900, 500, 400, 100, 90, 50, 40, 10, 9, 5, 4, 1};
    private static final String[] SYMBOLS = {"M", "CM", "D", "CD", "C", "XC", "L", "XL", "X", "IX", "V", "IV", "I"};

    private RomanNumeralCodec() {
    }

    public static String toRoman(int number) {
        if (number < 1 || number > 3999) {
            throw new IllegalArgumentException("Roman numerals require range [1, 3999], got: " + number);
        }
        StringBuilder sb = new StringBuilder();
        int rem = number;
        for (int i = 0; i < VALUES.length; i++) {
            while (rem >= VALUES[i]) {
                sb.append(SYMBOLS[i]);
                rem -= VALUES[i];
            }
        }
        return sb.toString();
    }

    public static int fromRoman(String roman) {
        Objects.requireNonNull(roman, "roman must not be null");
        String s = roman.trim().toUpperCase(Locale.ROOT);
        if (s.isEmpty()) {
            throw new IllegalArgumentException("Roman numeral must not be empty");
        }
        int total = 0;
        int i = 0;
        while (i < s.length()) {
            int curr = charValue(s.charAt(i));
            int next = (i + 1 < s.length()) ? charValue(s.charAt(i + 1)) : 0;
            if (curr < next) {
                total += (next - curr);
                i += 2;
            } else {
                total += curr;
                i++;
            }
        }
        if (total < 1 || total > 3999 || !toRoman(total).equals(s)) {
            throw new IllegalArgumentException("Non-canonical or invalid Roman numeral: " + roman);
        }
        return total;
    }

    private static int charValue(char c) {
        return switch (c) {
            case 'I' -> 1;
            case 'V' -> 5;
            case 'X' -> 10;
            case 'L' -> 50;
            case 'C' -> 100;
            case 'D' -> 500;
            case 'M' -> 1000;
            default -> throw new IllegalArgumentException("Invalid Roman character: " + c);
        };
    }
}

package com.msp.text.braille;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * Bidirectional Grade-1 English/digit to Unicode Braille ({@code U+2800..U+28FF}) codec.
 */
public final class BrailleUnicodeCodec {

    private static final char NUMBER_SIGN = '\u283C'; // ⠼
    private static final String LETTERS = "abcdefghijklmnopqrstuvwxyz";
    private static final String BRAILLE_LETTERS = "⠁⠃⠉⠙⠑⠋⠛⠓⠊⠚⠅⠇⠍⠝⠕⠏⠟⠗⠎⠞⠥⠧⠺⠭⠽⠵";
    private static final String DIGITS = "1234567890";
    private static final String BRAILLE_DIGITS = "⠁⠃⠉⠙⠑⠋⠛⠓⠊⠚";

    private static final Map<Character, Character> TO_BRAILLE = new HashMap<>();
    private static final Map<Character, Character> FROM_BRAILLE_LETTER = new HashMap<>();
    private static final Map<Character, Character> FROM_BRAILLE_DIGIT = new HashMap<>();

    static {
        for (int i = 0; i < LETTERS.length(); i++) {
            TO_BRAILLE.put(LETTERS.charAt(i), BRAILLE_LETTERS.charAt(i));
            FROM_BRAILLE_LETTER.put(BRAILLE_LETTERS.charAt(i), LETTERS.charAt(i));
        }
        for (int i = 0; i < DIGITS.length(); i++) {
            FROM_BRAILLE_DIGIT.put(BRAILLE_DIGITS.charAt(i), DIGITS.charAt(i));
        }
        TO_BRAILLE.put(' ', ' ');
        FROM_BRAILLE_LETTER.put(' ', ' ');
    }

    private BrailleUnicodeCodec() {
    }

    public static String encode(String text) {
        Objects.requireNonNull(text, "text must not be null");
        String lower = text.toLowerCase(Locale.ROOT);
        StringBuilder sb = new StringBuilder();
        boolean inNumber = false;
        for (int i = 0; i < lower.length(); i++) {
            char c = lower.charAt(i);
            int dIdx = DIGITS.indexOf(c);
            if (dIdx >= 0) {
                if (!inNumber) {
                    sb.append(NUMBER_SIGN);
                    inNumber = true;
                }
                sb.append(BRAILLE_DIGITS.charAt(dIdx));
            } else {
                inNumber = false;
                Character b = TO_BRAILLE.get(c);
                if (b == null) {
                    throw new IllegalArgumentException("Unsupported character for Braille: " + c);
                }
                sb.append(b);
            }
        }
        return sb.toString();
    }

    public static String decode(String braille) {
        Objects.requireNonNull(braille, "braille must not be null");
        StringBuilder sb = new StringBuilder();
        boolean inNumber = false;
        for (int i = 0; i < braille.length(); i++) {
            char c = braille.charAt(i);
            if (c == NUMBER_SIGN) {
                inNumber = true;
                continue;
            }
            if (c == ' ') {
                inNumber = false;
                sb.append(' ');
                continue;
            }
            if (inNumber) {
                Character d = FROM_BRAILLE_DIGIT.get(c);
                if (d != null) {
                    sb.append(d);
                    continue;
                }
                inNumber = false;
            }
            Character l = FROM_BRAILLE_LETTER.get(c);
            if (l == null) {
                throw new IllegalArgumentException("Unsupported Braille character: " + c);
            }
            sb.append(l);
        }
        return sb.toString();
    }
}

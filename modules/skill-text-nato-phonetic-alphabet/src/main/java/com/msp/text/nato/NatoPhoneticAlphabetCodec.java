package com.msp.text.nato;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * ICAO / NATO phonetic alphabet ({@code Alfa}, {@code Bravo}, ..., {@code Zulu}, digits) encoder and decoder.
 */
public final class NatoPhoneticAlphabetCodec {

    private static final Map<Character, String> TO_WORD = new HashMap<>();
    private static final Map<String, Character> FROM_WORD = new HashMap<>();

    static {
        String[][] entries = {
                {"A", "Alfa"}, {"B", "Bravo"}, {"C", "Charlie"}, {"D", "Delta"}, {"E", "Echo"},
                {"F", "Foxtrot"}, {"G", "Golf"}, {"H", "Hotel"}, {"I", "India"}, {"J", "Juliett"},
                {"K", "Kilo"}, {"L", "Lima"}, {"M", "Mike"}, {"N", "November"}, {"O", "Oscar"},
                {"P", "Papa"}, {"Q", "Quebec"}, {"R", "Romeo"}, {"S", "Sierra"}, {"T", "Tango"},
                {"U", "Uniform"}, {"V", "Victor"}, {"W", "Whiskey"}, {"X", "X-ray"}, {"Y", "Yankee"},
                {"Z", "Zulu"},
                {"0", "Zero"}, {"1", "One"}, {"2", "Two"}, {"3", "Three"}, {"4", "Four"},
                {"5", "Five"}, {"6", "Six"}, {"7", "Seven"}, {"8", "Eight"}, {"9", "Nine"}
        };
        for (String[] e : entries) {
            char ch = e[0].charAt(0);
            TO_WORD.put(ch, e[1]);
            FROM_WORD.put(e[1].toLowerCase(Locale.ROOT), ch);
        }
        FROM_WORD.put("alpha", 'A');
        FROM_WORD.put("juliet", 'J');
        FROM_WORD.put("xray", 'X');
    }

    private NatoPhoneticAlphabetCodec() {
    }

    public static List<String> encode(String input) {
        Objects.requireNonNull(input, "input must not be null");
        List<String> words = new ArrayList<>();
        String upper = input.toUpperCase(Locale.ROOT);
        for (int i = 0; i < upper.length(); i++) {
            char c = upper.charAt(i);
            if (Character.isWhitespace(c)) continue;
            String w = TO_WORD.get(c);
            if (w == null) {
                throw new IllegalArgumentException("Unsupported character for NATO encoding: " + c);
            }
            words.add(w);
        }
        return List.copyOf(words);
    }

    public static String decode(List<String> phoneticWords) {
        Objects.requireNonNull(phoneticWords, "phoneticWords must not be null");
        StringBuilder sb = new StringBuilder(phoneticWords.size());
        for (String word : phoneticWords) {
            Character c = FROM_WORD.get(word.trim().toLowerCase(Locale.ROOT));
            if (c == null) {
                throw new IllegalArgumentException("Unknown NATO phonetic word: " + word);
            }
            sb.append(c);
        }
        return sb.toString();
    }
}

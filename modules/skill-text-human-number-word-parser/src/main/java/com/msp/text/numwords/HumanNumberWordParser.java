package com.msp.text.numwords;

import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * Parses English and Korean natural-language number expressions into exact {@code long} values.
 */
public final class HumanNumberWordParser {

    private static final Map<String, Long> EN_SMALL = Map.ofEntries(
            Map.entry("zero", 0L), Map.entry("one", 1L), Map.entry("two", 2L), Map.entry("three", 3L),
            Map.entry("four", 4L), Map.entry("five", 5L), Map.entry("six", 6L), Map.entry("seven", 7L),
            Map.entry("eight", 8L), Map.entry("nine", 9L), Map.entry("ten", 10L), Map.entry("eleven", 11L),
            Map.entry("twelve", 12L), Map.entry("thirteen", 13L), Map.entry("fourteen", 14L),
            Map.entry("fifteen", 15L), Map.entry("sixteen", 16L), Map.entry("seventeen", 17L),
            Map.entry("eighteen", 18L), Map.entry("nineteen", 19L), Map.entry("twenty", 20L),
            Map.entry("thirty", 30L), Map.entry("forty", 40L), Map.entry("fifty", 50L),
            Map.entry("sixty", 60L), Map.entry("seventy", 70L), Map.entry("eighty", 80L), Map.entry("ninety", 90L)
    );

    private static final Map<String, Long> EN_SCALE = Map.of(
            "thousand", 1_000L,
            "million", 1_000_000L,
            "billion", 1_000_000_000L
    );

    private static final Map<Character, Long> KR_DIGITS = Map.ofEntries(
            Map.entry('영', 0L), Map.entry('공', 0L), Map.entry('일', 1L), Map.entry('이', 2L),
            Map.entry('삼', 3L), Map.entry('사', 4L), Map.entry('오', 5L), Map.entry('육', 6L),
            Map.entry('칠', 7L), Map.entry('팔', 8L), Map.entry('구', 9L)
    );

    private static final Map<Character, Long> KR_SMALL_UNIT = Map.of(
            '십', 10L, '백', 100L, '천', 1000L
    );

    private static final Map<Character, Long> KR_BIG_UNIT = Map.of(
            '만', 10_000L, '억', 100_000_000L, '조', 1_000_000_000_000L
    );

    private HumanNumberWordParser() {
    }

    public static long parseEnglish(String text) {
        Objects.requireNonNull(text, "text must not be null");
        String cleaned = text.trim().toLowerCase(Locale.ROOT).replace('-', ' ');
        if (cleaned.isEmpty()) throw new IllegalArgumentException("Empty input");
        boolean negative = false;
        if (cleaned.startsWith("minus ") || cleaned.startsWith("negative ")) {
            negative = true;
            cleaned = cleaned.substring(cleaned.indexOf(' ') + 1).trim();
        }
        String[] tokens = cleaned.split("\\s+");
        long total = 0L;
        long current = 0L;
        for (String tok : tokens) {
            if ("and".equals(tok)) continue;
            if (EN_SMALL.containsKey(tok)) {
                current += EN_SMALL.get(tok);
            } else if ("hundred".equals(tok)) {
                current = (current == 0 ? 1 : current) * 100L;
            } else if (EN_SCALE.containsKey(tok)) {
                total += (current == 0 ? 1 : current) * EN_SCALE.get(tok);
                current = 0L;
            } else {
                throw new IllegalArgumentException("Unknown English number token: " + tok);
            }
        }
        long result = total + current;
        return negative ? -result : result;
    }

    public static long parseKorean(String text) {
        Objects.requireNonNull(text, "text must not be null");
        String cleaned = text.replaceAll("\\s+", "");
        if (cleaned.isEmpty()) throw new IllegalArgumentException("Empty input");
        long total = 0L;
        long section = 0L;
        long digit = 0L;
        boolean hasDigit = false;

        for (int i = 0; i < cleaned.length(); i++) {
            char c = cleaned.charAt(i);
            if (KR_DIGITS.containsKey(c)) {
                digit = KR_DIGITS.get(c);
                hasDigit = true;
            } else if (KR_SMALL_UNIT.containsKey(c)) {
                section += (hasDigit ? digit : 1L) * KR_SMALL_UNIT.get(c);
                digit = 0L;
                hasDigit = false;
            } else if (KR_BIG_UNIT.containsKey(c)) {
                section += digit;
                total += (section == 0 ? 1L : section) * KR_BIG_UNIT.get(c);
                section = 0L;
                digit = 0L;
                hasDigit = false;
            } else {
                throw new IllegalArgumentException("Unknown Korean number character: " + c);
            }
        }
        return total + section + digit;
    }
}

package com.msp.text.sentences;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Pure Java sentence boundary splitter that preserves abbreviations (Dr., Mr., e.g., i.e., v1.2)
 * and numeric decimals while splitting on terminal punctuation ({@code .}, {@code !}, {@code ?}).
 */
public final class SentenceBoundarySplitter {

    private static final Set<String> ABBREVIATIONS = Set.of(
            "mr", "mrs", "ms", "dr", "prof", "sr", "jr", "st", "vs", "etc",
            "eg", "ie", "e.g", "i.e", "fig", "no", "vol", "inc", "ltd", "corp"
    );

    private SentenceBoundarySplitter() {
    }

    public static List<String> split(String text) {
        if (text == null || text.isBlank()) {
            return List.of();
        }
        List<String> sentences = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        int len = text.length();

        for (int i = 0; i < len; i++) {
            char c = text.charAt(i);
            current.append(c);

            if (c == '.' || c == '!' || c == '?') {
                // Consume consecutive punctuation like "..." or "?!"
                while (i + 1 < len && (text.charAt(i + 1) == '.' || text.charAt(i + 1) == '!' || text.charAt(i + 1) == '?')) {
                    current.append(text.charAt(++i));
                }
                boolean nextIsEndOrSpace = (i + 1 >= len) || Character.isWhitespace(text.charAt(i + 1));
                if (!nextIsEndOrSpace) {
                    continue;
                }
                if (c == '.' && isAbbreviationEnding(current)) {
                    continue;
                }
                String trimmed = current.toString().trim();
                if (!trimmed.isEmpty()) {
                    sentences.add(trimmed);
                }
                current.setLength(0);
            }
        }
        String tail = current.toString().trim();
        if (!tail.isEmpty()) {
            sentences.add(tail);
        }
        return List.copyOf(sentences);
    }

    private static boolean isAbbreviationEnding(StringBuilder sb) {
        int end = sb.length() - 1; // index of '.'
        int start = end - 1;
        while (start >= 0 && !Character.isWhitespace(sb.charAt(start))) {
            start--;
        }
        String token = sb.substring(start + 1, end).toLowerCase(Locale.ROOT);
        if (ABBREVIATIONS.contains(token)) {
            return true;
        }
        // Single uppercase initial like "J."
        return token.length() == 1 && Character.isLetter(token.charAt(0));
    }
}

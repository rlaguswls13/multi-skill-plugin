package com.msp.val.homoglyph;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Detects obfuscated profanity/spam normalized across leetspeak, homoglyphs, punctuation, and repetition.
 */
public final class ProfanityHomoglyphShield {

    private static final Map<Character, Character> HOMOGLYPHS = Map.ofEntries(
            Map.entry('@', 'a'), Map.entry('4', 'a'),
            Map.entry('3', 'e'), Map.entry('1', 'i'), Map.entry('!', 'i'),
            Map.entry('0', 'o'), Map.entry('$', 's'), Map.entry('5', 's'),
            Map.entry('7', 't'), Map.entry('\u0430', 'a'), Map.entry('\u0435', 'e'),
            Map.entry('\u043E', 'o'), Map.entry('\u0440', 'p'), Map.entry('\u0441', 'c')
    );

    private final List<String> normalizedBannedTerms;

    public ProfanityHomoglyphShield(Set<String> bannedTerms) {
        Objects.requireNonNull(bannedTerms, "bannedTerms must not be null");
        this.normalizedBannedTerms = bannedTerms.stream()
                .filter(t -> t != null && !t.isBlank())
                .map(ProfanityHomoglyphShield::normalize)
                .distinct()
                .toList();
    }

    public static String normalize(String input) {
        if (input == null) return "";
        String nfkc = Normalizer.normalize(input, Normalizer.Form.NFKC).toLowerCase(Locale.ROOT);
        StringBuilder sb = new StringBuilder(nfkc.length());
        char prev = '\0';
        for (int i = 0; i < nfkc.length(); i++) {
            char c = nfkc.charAt(i);
            c = HOMOGLYPHS.getOrDefault(c, c);
            if (Character.isLetterOrDigit(c)) {
                if (c != prev) {
                    sb.append(c);
                    prev = c;
                }
            }
        }
        return sb.toString();
    }

    public List<String> findMatches(String text) {
        String norm = normalize(text);
        List<String> hits = new ArrayList<>();
        for (String term : normalizedBannedTerms) {
            if (!term.isEmpty() && norm.contains(term)) {
                hits.add(term);
            }
        }
        return List.copyOf(hits);
    }

    public boolean containsBlockedTerm(String text) {
        return !findMatches(text).isEmpty();
    }
}

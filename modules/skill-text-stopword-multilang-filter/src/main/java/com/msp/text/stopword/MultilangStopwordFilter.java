package com.msp.text.stopword;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

/**
 * Filters built-in English and Korean stopwords (plus custom additions) from token lists or raw text.
 */
public final class MultilangStopwordFilter {

    private static final Set<String> EN_STOPWORDS = Set.of(
            "a", "an", "and", "are", "as", "at", "be", "but", "by", "for", "from", "if",
            "in", "into", "is", "it", "no", "not", "of", "on", "or", "such", "that", "the",
            "their", "then", "there", "these", "they", "this", "to", "was", "will", "with"
    );

    private static final Set<String> KO_STOPWORDS = Set.of(
            "이", "그", "저", "것", "수", "등", "들", "및", "에", "에서", "의", "을", "를",
            "은", "는", "가", "와", "과", "도", "로", "으로", "하다", "있다", "되다", "그리고", "하지만"
    );

    private final Set<String> stopwords;

    public MultilangStopwordFilter(Set<String> stopwords) {
        this.stopwords = Set.copyOf(Objects.requireNonNull(stopwords, "stopwords"));
    }

    public static MultilangStopwordFilter defaultEnKo(Collection<String> extraStopwords) {
        Set<String> merged = new HashSet<>(EN_STOPWORDS);
        merged.addAll(KO_STOPWORDS);
        if (extraStopwords != null) {
            for (String s : extraStopwords) merged.add(s.toLowerCase(Locale.ROOT));
        }
        return new MultilangStopwordFilter(merged);
    }

    public boolean isStopword(String token) {
        return token != null && stopwords.contains(token.toLowerCase(Locale.ROOT));
    }

    public List<String> filterTokens(List<String> tokens) {
        Objects.requireNonNull(tokens, "tokens");
        List<String> out = new ArrayList<>();
        for (String t : tokens) {
            if (t == null) continue;
            String norm = t.trim().toLowerCase(Locale.ROOT);
            if (!norm.isEmpty() && !stopwords.contains(norm)) out.add(norm);
        }
        return out;
    }

    public List<String> tokenizeAndFilter(String text) {
        Objects.requireNonNull(text, "text");
        String[] parts = text.split("[^\\p{L}\\p{Nd}]+");
        return filterTokens(List.of(parts));
    }
}

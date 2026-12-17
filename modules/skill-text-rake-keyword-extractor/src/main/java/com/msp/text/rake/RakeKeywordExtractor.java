package com.msp.text.rake;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Pure Java RAKE (Rapid Automatic Keyword Extraction) algorithm.
 * Splits text by punctuation and stopwords into candidate phrases and scores them by sum(deg(w) / freq(w)).
 */
public final class RakeKeywordExtractor {

    public record KeywordPhrase(String phrase, double score) {}

    private static final Set<String> DEFAULT_STOPWORDS = Set.of(
            "a", "an", "and", "are", "as", "at", "be", "by", "for", "from", "has", "he",
            "in", "is", "it", "its", "of", "on", "or", "that", "the", "to", "was", "were",
            "will", "with", "this", "these", "those", "can", "into", "using"
    );

    private final Set<String> stopwords;

    public RakeKeywordExtractor(Set<String> stopwords) {
        this.stopwords = stopwords == null ? DEFAULT_STOPWORDS : Set.copyOf(stopwords);
    }

    public RakeKeywordExtractor() {
        this(DEFAULT_STOPWORDS);
    }

    public List<KeywordPhrase> extract(String text, int topK) {
        if (text == null || text.isBlank()) return List.of();
        if (topK <= 0) throw new IllegalArgumentException("topK must be > 0");

        List<List<String>> phrases = new ArrayList<>();
        for (String clause : text.split("[.!?,;:\\n\\r()\\[\\]\"]+")) {
            List<String> current = new ArrayList<>();
            for (String raw : clause.toLowerCase(Locale.ROOT).trim().split("\\s+")) {
                String word = raw.replaceAll("[^\\p{L}\\p{N}-]", "");
                if (word.isEmpty() || stopwords.contains(word)) {
                    if (!current.isEmpty()) {
                        phrases.add(List.copyOf(current));
                        current.clear();
                    }
                } else {
                    current.add(word);
                }
            }
            if (!current.isEmpty()) {
                phrases.add(List.copyOf(current));
            }
        }

        Map<String, Integer> freq = new LinkedHashMap<>();
        Map<String, Integer> degree = new LinkedHashMap<>();
        for (List<String> phrase : phrases) {
            int degInc = phrase.size() - 1;
            for (String w : phrase) {
                freq.merge(w, 1, Integer::sum);
                degree.merge(w, degInc + 1, Integer::sum);
            }
        }

        Map<String, Double> phraseScores = new LinkedHashMap<>();
        for (List<String> phrase : phrases) {
            String key = String.join(" ", phrase);
            double score = 0.0;
            for (String w : phrase) {
                score += (double) degree.get(w) / freq.get(w);
            }
            phraseScores.putIfAbsent(key, score);
        }

        return phraseScores.entrySet().stream()
                .map(e -> new KeywordPhrase(e.getKey(), e.getValue()))
                .sorted(Comparator.comparingDouble(KeywordPhrase::score).reversed()
                        .thenComparing(KeywordPhrase::phrase))
                .limit(topK)
                .toList();
    }
}

package com.msp.text.tfidf;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Computes smooth TF-IDF sparse document vectors ({@code tf * (log((N + 1) / (df + 1)) + 1)})
 * and cosine similarity between documents.
 */
public final class TfIdfVectorizer {

    private final List<List<String>> corpus = new ArrayList<>();
    private final Map<String, Integer> docFreq = new HashMap<>();

    public void addDocument(String text) {
        addTokens(tokenize(text));
    }

    public void addTokens(List<String> tokens) {
        Objects.requireNonNull(tokens, "tokens");
        List<String> norm = new ArrayList<>(tokens.size());
        Set<String> unique = new HashSet<>();
        for (String t : tokens) {
            if (t == null || t.isBlank()) continue;
            String lw = t.toLowerCase(Locale.ROOT);
            norm.add(lw);
            unique.add(lw);
        }
        corpus.add(norm);
        for (String u : unique) docFreq.merge(u, 1, Integer::sum);
    }

    public Map<String, Double> vectorize(String text) {
        return vectorizeTokens(tokenize(text));
    }

    public Map<String, Double> vectorizeTokens(List<String> tokens) {
        Objects.requireNonNull(tokens, "tokens");
        Map<String, Integer> counts = new LinkedHashMap<>();
        int total = 0;
        for (String t : tokens) {
            if (t == null || t.isBlank()) continue;
            counts.merge(t.toLowerCase(Locale.ROOT), 1, Integer::sum);
            total++;
        }
        if (total == 0) return Map.of();
        int n = Math.max(1, corpus.size());
        Map<String, Double> vec = new LinkedHashMap<>();
        for (Map.Entry<String, Integer> e : counts.entrySet()) {
            double tf = (double) e.getValue() / total;
            int df = docFreq.getOrDefault(e.getKey(), 0);
            double idf = Math.log((double) (n + 1) / (df + 1)) + 1.0;
            vec.put(e.getKey(), tf * idf);
        }
        return vec;
    }

    public static double cosineSimilarity(Map<String, Double> a, Map<String, Double> b) {
        Objects.requireNonNull(a, "a");
        Objects.requireNonNull(b, "b");
        if (a.isEmpty() || b.isEmpty()) return 0.0;
        double dot = 0.0, normA = 0.0, normB = 0.0;
        for (Map.Entry<String, Double> e : a.entrySet()) {
            double va = e.getValue();
            normA += va * va;
            Double vb = b.get(e.getKey());
            if (vb != null) dot += va * vb;
        }
        for (double vb : b.values()) normB += vb * vb;
        if (normA == 0.0 || normB == 0.0) return 0.0;
        return dot / (Math.sqrt(normA) * Math.sqrt(normB));
    }

    public static List<String> tokenize(String text) {
        Objects.requireNonNull(text, "text");
        List<String> out = new ArrayList<>();
        for (String part : text.split("[^\\p{L}\\p{Nd}]+")) {
            if (!part.isEmpty()) out.add(part.toLowerCase(Locale.ROOT));
        }
        return out;
    }
}

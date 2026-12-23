package com.msp.prob.naivebayes;

import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Pure Java Laplace-smoothed Multinomial Naive Bayes text classifier using log-probabilities.
 */
public final class MultinomialNaiveBayesClassifier {

    private final double alpha;
    private final Map<String, Integer> docCounts = new LinkedHashMap<>();
    private final Map<String, Map<String, Integer>> tokenCounts = new HashMap<>();
    private final Map<String, Integer> totalTokensPerClass = new HashMap<>();
    private final Set<String> vocab = new HashSet<>();
    private int totalDocs = 0;

    public MultinomialNaiveBayesClassifier(double laplaceAlpha) {
        if (laplaceAlpha <= 0.0) {
            throw new IllegalArgumentException("laplaceAlpha must be > 0");
        }
        this.alpha = laplaceAlpha;
    }

    public void train(String label, List<String> tokens) {
        Objects.requireNonNull(label, "label must not be null");
        Objects.requireNonNull(tokens, "tokens must not be null");
        docCounts.merge(label, 1, Integer::sum);
        totalDocs++;
        Map<String, Integer> counts = tokenCounts.computeIfAbsent(label, k -> new HashMap<>());
        int added = 0;
        for (String t : tokens) {
            if (t == null || t.isBlank()) continue;
            String norm = t.toLowerCase();
            counts.merge(norm, 1, Integer::sum);
            vocab.add(norm);
            added++;
        }
        totalTokensPerClass.merge(label, added, Integer::sum);
    }

    public Map<String, Double> scoreLogProbabilities(List<String> tokens) {
        if (totalDocs == 0) {
            throw new IllegalStateException("Classifier has not been trained");
        }
        Map<String, Double> scores = new LinkedHashMap<>();
        int v = Math.max(1, vocab.size());
        for (var e : docCounts.entrySet()) {
            String label = e.getKey();
            double logProb = Math.log((double) e.getValue() / totalDocs);
            Map<String, Integer> counts = tokenCounts.getOrDefault(label, Map.of());
            double denom = totalTokensPerClass.getOrDefault(label, 0) + alpha * v;
            for (String t : tokens) {
                if (t == null || t.isBlank()) continue;
                int c = counts.getOrDefault(t.toLowerCase(), 0);
                logProb += Math.log((c + alpha) / denom);
            }
            scores.put(label, logProb);
        }
        return scores;
    }

    public String predict(List<String> tokens) {
        Map<String, Double> scores = scoreLogProbabilities(tokens);
        return scores.entrySet().stream()
                .max(Map.Entry.comparingByValue())
                .orElseThrow()
                .getKey();
    }
}

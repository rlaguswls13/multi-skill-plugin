package com.msp.text.textrank;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Pure Java TextRank extractive sentence summarizer.
 * Builds a sentence similarity graph via token overlap and runs PageRank iterations.
 */
public final class TextRankSummarizer {

    public record RankedSentence(int index, String text, double score) {}

    private TextRankSummarizer() {
    }

    public static List<RankedSentence> summarize(List<String> sentences, int topK) {
        if (sentences == null || sentences.isEmpty()) {
            return List.of();
        }
        if (topK <= 0) {
            throw new IllegalArgumentException("topK must be > 0");
        }
        int n = sentences.size();
        List<Set<String>> tokenSets = new ArrayList<>(n);
        for (String s : sentences) {
            tokenSets.add(tokenize(s));
        }

        double[][] weight = new double[n][n];
        double[] rowSum = new double[n];
        for (int i = 0; i < n; i++) {
            for (int j = i + 1; j < n; j++) {
                double sim = similarity(tokenSets.get(i), tokenSets.get(j));
                if (sim > 0.0) {
                    weight[i][j] = sim;
                    weight[j][i] = sim;
                    rowSum[i] += sim;
                    rowSum[j] += sim;
                }
            }
        }

        double[] scores = new double[n];
        for (int i = 0; i < n; i++) scores[i] = 1.0 / n;
        double d = 0.85;
        for (int iter = 0; iter < 30; iter++) {
            double[] next = new double[n];
            for (int i = 0; i < n; i++) {
                double sum = 0.0;
                for (int j = 0; j < n; j++) {
                    if (weight[j][i] > 0.0 && rowSum[j] > 0.0) {
                        sum += (weight[j][i] / rowSum[j]) * scores[j];
                    }
                }
                next[i] = (1.0 - d) / n + d * sum;
            }
            scores = next;
        }

        List<RankedSentence> ranked = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            ranked.add(new RankedSentence(i, sentences.get(i), scores[i]));
        }
        ranked.sort(Comparator.comparingDouble(RankedSentence::score).reversed()
                .thenComparingInt(RankedSentence::index));
        int limit = Math.min(topK, n);
        List<RankedSentence> top = new ArrayList<>(ranked.subList(0, limit));
        top.sort(Comparator.comparingInt(RankedSentence::index));
        return List.copyOf(top);
    }

    private static double similarity(Set<String> a, Set<String> b) {
        if (a.isEmpty() || b.isEmpty()) return 0.0;
        int overlap = 0;
        for (String w : a) {
            if (b.contains(w)) overlap++;
        }
        if (overlap == 0) return 0.0;
        double denom = Math.log(a.size() + 1.0) + Math.log(b.size() + 1.0);
        return denom == 0.0 ? 0.0 : overlap / denom;
    }

    private static Set<String> tokenize(String s) {
        Set<String> set = new HashSet<>();
        if (s == null) return set;
        for (String tok : s.toLowerCase(Locale.ROOT).split("[^\\p{L}\\p{N}]+")) {
            if (tok.length() > 1) set.add(tok);
        }
        return set;
    }
}

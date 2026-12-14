package com.msp.text.symspell;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Symmetric Delete (SymSpell) fast typo corrector with frequency-ranked suggestions (Pure Java 21).
 */
public final class SymSpellCorrector {

    public record Suggestion(String term, int editDistance, long frequency) {
    }

    private final int maxEditDistance;
    private final Map<String, Long> dictionary = new LinkedHashMap<>();
    private final Map<String, List<String>> deletesIndex = new HashMap<>();

    public SymSpellCorrector(int maxEditDistance) {
        if (maxEditDistance < 1 || maxEditDistance > 3) {
            throw new IllegalArgumentException("maxEditDistance must be between 1 and 3");
        }
        this.maxEditDistance = maxEditDistance;
    }

    public void addWord(String word, long frequency) {
        Objects.requireNonNull(word, "word");
        String norm = word.trim().toLowerCase(Locale.ROOT);
        if (norm.isEmpty()) return;
        boolean isNew = !dictionary.containsKey(norm);
        dictionary.merge(norm, Math.max(1L, frequency), Long::sum);
        if (isNew) {
            for (String del : generateDeletes(norm, maxEditDistance)) {
                deletesIndex.computeIfAbsent(del, k -> new ArrayList<>()).add(norm);
            }
        }
    }

    public List<Suggestion> lookup(String input, int maxSuggestions) {
        Objects.requireNonNull(input, "input");
        String norm = input.trim().toLowerCase(Locale.ROOT);
        if (norm.isEmpty()) return List.of();

        Map<String, Suggestion> found = new HashMap<>();
        if (dictionary.containsKey(norm)) {
            found.put(norm, new Suggestion(norm, 0, dictionary.get(norm)));
        }

        Set<String> queryDeletes = generateDeletes(norm, maxEditDistance);
        queryDeletes.add(norm);

        for (String cand : queryDeletes) {
            List<String> dictWords = deletesIndex.get(cand);
            if (dictWords != null) {
                for (String w : dictWords) {
                    if (!found.containsKey(w)) {
                        int d = damerauLevenshtein(norm, w);
                        if (d <= maxEditDistance) {
                            found.put(w, new Suggestion(w, d, dictionary.get(w)));
                        }
                    }
                }
            }
            if (dictionary.containsKey(cand) && !found.containsKey(cand)) {
                int d = damerauLevenshtein(norm, cand);
                if (d <= maxEditDistance) {
                    found.put(cand, new Suggestion(cand, d, dictionary.get(cand)));
                }
            }
        }

        return found.values().stream()
                .sorted(Comparator.comparingInt(Suggestion::editDistance)
                        .thenComparing(Comparator.comparingLong(Suggestion::frequency).reversed())
                        .thenComparing(Suggestion::term))
                .limit(Math.max(1, maxSuggestions))
                .toList();
    }

    private static Set<String> generateDeletes(String word, int maxDist) {
        Set<String> result = new HashSet<>();
        ArrayDeque<String> queue = new ArrayDeque<>();
        queue.add(word);
        for (int d = 0; d < maxDist; d++) {
            int size = queue.size();
            for (int q = 0; q < size; q++) {
                String cur = queue.poll();
                if (cur == null || cur.length() <= 1) continue;
                for (int i = 0; i < cur.length(); i++) {
                    String del = cur.substring(0, i) + cur.substring(i + 1);
                    if (result.add(del)) {
                        queue.add(del);
                    }
                }
            }
        }
        return result;
    }

    private static int damerauLevenshtein(String a, String b) {
        int n = a.length(), m = b.length();
        int[][] dp = new int[n + 1][m + 1];
        for (int i = 0; i <= n; i++) dp[i][0] = i;
        for (int j = 0; j <= m; j++) dp[0][j] = j;
        for (int i = 1; i <= n; i++) {
            for (int j = 1; j <= m; j++) {
                int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                int v = Math.min(Math.min(dp[i - 1][j] + 1, dp[i][j - 1] + 1), dp[i - 1][j - 1] + cost);
                if (i > 1 && j > 1 && a.charAt(i - 1) == b.charAt(j - 2) && a.charAt(i - 2) == b.charAt(j - 1)) {
                    v = Math.min(v, dp[i - 2][j - 2] + 1);
                }
                dp[i][j] = v;
            }
        }
        return dp[n][m];
    }
}

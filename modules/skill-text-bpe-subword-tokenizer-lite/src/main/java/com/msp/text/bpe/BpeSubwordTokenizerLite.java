package com.msp.text.bpe;

import java.util.*;

/**
 * Pure Java 21 lightweight Byte-Pair Encoding (BPE) subword trainer, encoder, and decoder.
 */
public final class BpeSubwordTokenizerLite {

    public record MergeRule(String left, String right, String merged) {}

    private static final String EOW = "</w>";
    private final List<MergeRule> merges;
    private final Map<String, Integer> vocab;
    private final List<String> idToToken;

    private BpeSubwordTokenizerLite(List<MergeRule> merges, Map<String, Integer> vocab, List<String> idToToken) {
        this.merges = List.copyOf(merges);
        this.vocab = Map.copyOf(vocab);
        this.idToToken = List.copyOf(idToToken);
    }

    public static BpeSubwordTokenizerLite train(List<String> corpus, int numMerges) {
        if (corpus == null || corpus.isEmpty() || numMerges < 0) {
            throw new IllegalArgumentException("Corpus must be non-empty and numMerges >= 0");
        }
        Map<List<String>, Integer> wordFreq = new LinkedHashMap<>();
        for (String line : corpus) {
            if (line == null || line.isBlank()) continue;
            for (String w : line.trim().split("\\s+")) {
                List<String> syms = splitWord(w);
                wordFreq.merge(syms, 1, Integer::sum);
            }
        }
        List<MergeRule> rules = new ArrayList<>();
        for (int m = 0; m < numMerges; m++) {
            Map<String, Integer> pairCounts = new LinkedHashMap<>();
            Map<String, String[]> pairSplit = new HashMap<>();
            for (var e : wordFreq.entrySet()) {
                List<String> syms = e.getKey();
                for (int i = 0; i < syms.size() - 1; i++) {
                    String a = syms.get(i), b = syms.get(i + 1);
                    String key = a + "\u0000" + b;
                    pairCounts.merge(key, e.getValue(), Integer::sum);
                    pairSplit.putIfAbsent(key, new String[]{a, b});
                }
            }
            if (pairCounts.isEmpty()) break;
            String bestKey = null;
            int bestCount = 1;
            for (var e : pairCounts.entrySet()) {
                if (e.getValue() > bestCount) {
                    bestCount = e.getValue();
                    bestKey = e.getKey();
                }
            }
            if (bestKey == null) break;
            String[] pair = pairSplit.get(bestKey);
            String merged = pair[0] + pair[1];
            rules.add(new MergeRule(pair[0], pair[1], merged));

            Map<List<String>, Integer> updated = new LinkedHashMap<>();
            for (var e : wordFreq.entrySet()) {
                updated.merge(applyPair(e.getKey(), pair[0], pair[1], merged), e.getValue(), Integer::sum);
            }
            wordFreq = updated;
        }
        LinkedHashSet<String> tokens = new LinkedHashSet<>();
        for (List<String> syms : wordFreq.keySet()) {
            tokens.addAll(syms);
        }
        for (MergeRule r : rules) {
            tokens.add(r.merged());
        }
        List<String> idToTok = new ArrayList<>(tokens);
        Map<String, Integer> v = new LinkedHashMap<>();
        for (int i = 0; i < idToTok.size(); i++) {
            v.put(idToTok.get(i), i);
        }
        return new BpeSubwordTokenizerLite(rules, v, idToTok);
    }

    public List<String> tokenize(String text) {
        if (text == null || text.isBlank()) return List.of();
        List<String> out = new ArrayList<>();
        for (String w : text.trim().split("\\s+")) {
            List<String> syms = splitWord(w);
            for (MergeRule r : merges) {
                syms = applyPair(syms, r.left(), r.right(), r.merged());
            }
            out.addAll(syms);
        }
        return out;
    }

    public List<Integer> encode(String text) {
        List<Integer> ids = new ArrayList<>();
        for (String tok : tokenize(text)) {
            Integer id = vocab.get(tok);
            ids.add(id != null ? id : -1);
        }
        return ids;
    }

    public String decode(List<String> tokens) {
        StringBuilder sb = new StringBuilder();
        for (String t : tokens) {
            if (t.endsWith(EOW)) {
                sb.append(t, 0, t.length() - EOW.length()).append(' ');
            } else {
                sb.append(t);
            }
        }
        return sb.toString().trim();
    }

    public List<MergeRule> merges() { return merges; }
    public int vocabSize() { return idToToken.size(); }

    private static List<String> splitWord(String word) {
        List<String> syms = new ArrayList<>(word.length());
        for (int i = 0; i < word.length(); i++) {
            String ch = String.valueOf(word.charAt(i));
            syms.add(i == word.length() - 1 ? ch + EOW : ch);
        }
        return syms;
    }

    private static List<String> applyPair(List<String> syms, String left, String right, String merged) {
        List<String> out = new ArrayList<>(syms.size());
        int i = 0;
        while (i < syms.size()) {
            if (i < syms.size() - 1 && syms.get(i).equals(left) && syms.get(i + 1).equals(right)) {
                out.add(merged);
                i += 2;
            } else {
                out.add(syms.get(i));
                i++;
            }
        }
        return out;
    }
}

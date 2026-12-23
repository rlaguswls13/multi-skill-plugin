package com.msp.text.drain;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Drain-style online unstructured log template miner clustering similar log lines into <*> templates.
 */
public final class LogDrainTemplateMiner {

    public record LogCluster(int clusterId, List<String> templateTokens, long count) {
        public String templateString() {
            return String.join(" ", templateTokens);
        }
    }

    private static final class MutableCluster {
        final int id;
        final List<String> tokens;
        long count;

        MutableCluster(int id, List<String> tokens) {
            this.id = id;
            this.tokens = new ArrayList<>(tokens);
            this.count = 1;
        }
    }

    private final double similarityThreshold;
    private final Map<Integer, List<MutableCluster>> byLength = new HashMap<>();
    private int nextClusterId = 1;

    public LogDrainTemplateMiner(double similarityThreshold) {
        if (similarityThreshold <= 0.0 || similarityThreshold > 1.0) {
            throw new IllegalArgumentException("similarityThreshold must be in (0, 1]");
        }
        this.similarityThreshold = similarityThreshold;
    }

    public synchronized LogCluster ingest(String logLine) {
        Objects.requireNonNull(logLine, "logLine must not be null");
        List<String> tokens = tokenize(logLine);
        List<MutableCluster> candidates = byLength.computeIfAbsent(tokens.size(), k -> new ArrayList<>());

        MutableCluster best = null;
        double bestSim = -1.0;
        for (MutableCluster c : candidates) {
            double sim = similarity(c.tokens, tokens);
            if (sim >= similarityThreshold && sim > bestSim) {
                bestSim = sim;
                best = c;
            }
        }
        if (best != null) {
            best.count++;
            for (int i = 0; i < tokens.size(); i++) {
                if (!best.tokens.get(i).equals(tokens.get(i))) {
                    best.tokens.set(i, "<*>");
                }
            }
            return new LogCluster(best.id, List.copyOf(best.tokens), best.count);
        }
        MutableCluster created = new MutableCluster(nextClusterId++, tokens);
        candidates.add(created);
        return new LogCluster(created.id, List.copyOf(created.tokens), created.count);
    }

    public synchronized List<LogCluster> clusters() {
        List<LogCluster> out = new ArrayList<>();
        for (List<MutableCluster> list : byLength.values()) {
            for (MutableCluster c : list) {
                out.add(new LogCluster(c.id, List.copyOf(c.tokens), c.count));
            }
        }
        return List.copyOf(out);
    }

    private static List<String> tokenize(String line) {
        String trimmed = line.trim();
        if (trimmed.isEmpty()) return List.of();
        return List.of(trimmed.split("\\s+"));
    }

    private static double similarity(List<String> template, List<String> tokens) {
        if (template.isEmpty()) return 1.0;
        int matched = 0;
        for (int i = 0; i < template.size(); i++) {
            String t = template.get(i);
            if ("<*>".equals(t) || t.equals(tokens.get(i))) {
                matched++;
            }
        }
        return (double) matched / template.size();
    }
}

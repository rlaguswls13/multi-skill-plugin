package com.msp.prob.cosinelsh;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.Set;

/**
 * Random hyperplane Locality-Sensitive Hashing (LSH) index for approximate cosine similarity search.
 */
public final class CosineLshVectorIndex<T> {

    public record ScoredMatch<T>(T id, double cosineSimilarity) {}

    private final int dimensions;
    private final int hashBits;
    private final int numTables;
    private final double[][][] hyperplanes;
    private final List<Map<Long, List<T>>> tables;
    private final Map<T, double[]> vectors = new HashMap<>();

    public CosineLshVectorIndex(int dimensions, int hashBits, int numTables, Random random) {
        if (dimensions < 1 || hashBits < 1 || hashBits > 62 || numTables < 1) {
            throw new IllegalArgumentException("Invalid LSH parameters");
        }
        Objects.requireNonNull(random, "random must not be null");
        this.dimensions = dimensions;
        this.hashBits = hashBits;
        this.numTables = numTables;
        this.hyperplanes = new double[numTables][hashBits][dimensions];
        this.tables = new ArrayList<>(numTables);
        for (int t = 0; t < numTables; t++) {
            tables.add(new HashMap<>());
            for (int b = 0; b < hashBits; b++) {
                for (int d = 0; d < dimensions; d++) {
                    hyperplanes[t][b][d] = random.nextGaussian();
                }
            }
        }
    }

    public void add(T id, double[] vector) {
        Objects.requireNonNull(id, "id must not be null");
        if (vector == null || vector.length != dimensions) {
            throw new IllegalArgumentException("Vector dimension mismatch");
        }
        double[] copy = vector.clone();
        vectors.put(id, copy);
        for (int t = 0; t < numTables; t++) {
            long sig = signature(t, copy);
            tables.get(t).computeIfAbsent(sig, k -> new ArrayList<>()).add(id);
        }
    }

    public List<ScoredMatch<T>> queryTopK(double[] query, int k) {
        if (query == null || query.length != dimensions || k < 1) {
            throw new IllegalArgumentException("Invalid query vector or k");
        }
        Set<T> candidates = new HashSet<>();
        for (int t = 0; t < numTables; t++) {
            long sig = signature(t, query);
            List<T> bucket = tables.get(t).get(sig);
            if (bucket != null) {
                candidates.addAll(bucket);
            }
        }
        return candidates.stream()
                .map(id -> new ScoredMatch<>(id, cosineSimilarity(query, vectors.get(id))))
                .sorted(Comparator.comparingDouble((ScoredMatch<T> m) -> m.cosineSimilarity()).reversed())
                .limit(k)
                .toList();
    }

    private long signature(int tableIdx, double[] v) {
        long sig = 0L;
        for (int b = 0; b < hashBits; b++) {
            double dot = 0.0;
            double[] plane = hyperplanes[tableIdx][b];
            for (int d = 0; d < dimensions; d++) {
                dot += plane[d] * v[d];
            }
            if (dot >= 0.0) {
                sig |= (1L << b);
            }
        }
        return sig;
    }

    public static double cosineSimilarity(double[] a, double[] b) {
        double dot = 0.0, na = 0.0, nb = 0.0;
        for (int i = 0; i < a.length; i++) {
            dot += a[i] * b[i];
            na += a[i] * a[i];
            nb += b[i] * b[i];
        }
        double denom = Math.sqrt(na) * Math.sqrt(nb);
        return denom == 0.0 ? 0.0 : dot / denom;
    }
}

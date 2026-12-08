package com.msp.prob.vosealias;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.random.RandomGenerator;

/**
 * Discrete weighted random sampler implementing Vose's Alias Method (Michael D. Vose, 1991).
 *
 * <ul>
 *   <li>Preprocessing complexity: {@code O(n)} time and {@code O(n)} space using primitive stacks.</li>
 *   <li>Sampling complexity: {@code O(1)} time (one uniform integer + one uniform double).</li>
 *   <li>Supports deterministic testing via seeded {@link Random} / {@link RandomGenerator}.</li>
 * </ul>
 *
 * @param <T> sampled item type
 */
public final class VoseAliasSampler<T> {

    private final List<T> items;
    private final double[] normalizedProbs;
    private final double[] prob;
    private final int[] alias;
    private final RandomGenerator defaultRandom;

    private VoseAliasSampler(List<T> items, double[] weights, RandomGenerator random) {
        Objects.requireNonNull(items, "items must not be null");
        Objects.requireNonNull(weights, "weights must not be null");
        Objects.requireNonNull(random, "random must not be null");
        if (items.isEmpty()) {
            throw new IllegalArgumentException("items must not be empty");
        }
        if (items.size() != weights.length) {
            throw new IllegalArgumentException(
                    "items size (" + items.size() + ") must equal weights length (" + weights.length + ")");
        }

        int n = items.size();
        double totalWeight = 0.0;
        for (int i = 0; i < n; i++) {
            Objects.requireNonNull(items.get(i), "items[" + i + "] must not be null");
            double w = weights[i];
            if (!Double.isFinite(w) || w < 0.0) {
                throw new IllegalArgumentException("weights[" + i + "] must be finite and >= 0, got: " + w);
            }
            totalWeight += w;
        }
        if (totalWeight <= 0.0 || !Double.isFinite(totalWeight)) {
            throw new IllegalArgumentException("total weight must be finite and > 0, got: " + totalWeight);
        }

        this.items = List.copyOf(items);
        this.defaultRandom = random;
        this.normalizedProbs = new double[n];
        this.prob = new double[n];
        this.alias = new int[n];

        double[] scaled = new double[n];
        int[] small = new int[n];
        int[] large = new int[n];
        int smallTop = 0;
        int largeTop = 0;

        for (int i = 0; i < n; i++) {
            double p = weights[i] / totalWeight;
            normalizedProbs[i] = p;
            double s = p * n;
            scaled[i] = s;
            if (s < 1.0) {
                small[smallTop++] = i;
            } else {
                large[largeTop++] = i;
            }
        }

        while (smallTop > 0 && largeTop > 0) {
            int l = small[--smallTop];
            int g = large[--largeTop];
            prob[l] = scaled[l];
            alias[l] = g;
            scaled[g] = (scaled[g] + scaled[l]) - 1.0;
            if (scaled[g] < 1.0) {
                small[smallTop++] = g;
            } else {
                large[largeTop++] = g;
            }
        }

        while (largeTop > 0) {
            int g = large[--largeTop];
            prob[g] = 1.0;
            alias[g] = g;
        }
        while (smallTop > 0) {
            int l = small[--smallTop];
            prob[l] = 1.0;
            alias[l] = l;
        }
    }

    /**
     * Builds a sampler using a fresh default {@link Random}.
     */
    public static <T> VoseAliasSampler<T> of(List<T> items, double[] weights) {
        return new VoseAliasSampler<>(items, weights, new Random());
    }

    /**
     * Builds a deterministic sampler seeded with {@code seed}.
     */
    public static <T> VoseAliasSampler<T> of(List<T> items, double[] weights, long seed) {
        return new VoseAliasSampler<>(items, weights, new Random(seed));
    }

    /**
     * Builds a sampler with an explicit {@link RandomGenerator}.
     */
    public static <T> VoseAliasSampler<T> of(List<T> items, double[] weights, RandomGenerator random) {
        return new VoseAliasSampler<>(items, weights, random);
    }

    /**
     * Builds a sampler from a map of {@code item -> weight}.
     */
    public static <T> VoseAliasSampler<T> fromMap(Map<T, Double> weightedItems) {
        return fromMap(weightedItems, new Random());
    }

    /**
     * Builds a deterministic sampler from a map of {@code item -> weight} using {@code seed}.
     */
    public static <T> VoseAliasSampler<T> fromMap(Map<T, Double> weightedItems, long seed) {
        return fromMap(weightedItems, new Random(seed));
    }

    /**
     * Builds a sampler from a map of {@code item -> weight} using the provided {@link RandomGenerator}.
     */
    public static <T> VoseAliasSampler<T> fromMap(Map<T, Double> weightedItems, RandomGenerator random) {
        Objects.requireNonNull(weightedItems, "weightedItems must not be null");
        if (weightedItems.isEmpty()) {
            throw new IllegalArgumentException("weightedItems must not be empty");
        }
        List<T> itemList = new ArrayList<>(weightedItems.size());
        double[] weightArr = new double[weightedItems.size()];
        int idx = 0;
        for (Map.Entry<T, Double> entry : weightedItems.entrySet()) {
            Objects.requireNonNull(entry.getKey(), "map key must not be null");
            Objects.requireNonNull(entry.getValue(), "map weight must not be null");
            itemList.add(entry.getKey());
            weightArr[idx++] = entry.getValue();
        }
        return new VoseAliasSampler<>(itemList, weightArr, random);
    }

    /**
     * Samples a single item in O(1) time using this sampler's default RNG.
     */
    public T sample() {
        return items.get(sampleIndex(defaultRandom));
    }

    /**
     * Samples a single item in O(1) time using the caller-supplied {@link RandomGenerator}.
     */
    public T sample(RandomGenerator random) {
        return items.get(sampleIndex(random));
    }

    /**
     * Samples a zero-based index in O(1) time using this sampler's default RNG.
     */
    public int sampleIndex() {
        return sampleIndex(defaultRandom);
    }

    /**
     * Samples a zero-based index in O(1) time using the caller-supplied {@link RandomGenerator}.
     */
    public int sampleIndex(RandomGenerator random) {
        Objects.requireNonNull(random, "random must not be null");
        int column = random.nextInt(prob.length);
        return random.nextDouble() < prob[column] ? column : alias[column];
    }

    /**
     * Draws {@code count} independent samples in O(count) time.
     */
    public List<T> sampleMany(int count) {
        if (count < 0) {
            throw new IllegalArgumentException("count must be >= 0, got: " + count);
        }
        List<T> out = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            out.add(sample());
        }
        return List.copyOf(out);
    }

    public int size() {
        return items.size();
    }

    public double normalizedProbability(int index) {
        return normalizedProbs[index];
    }

    public List<T> items() {
        return items;
    }
}

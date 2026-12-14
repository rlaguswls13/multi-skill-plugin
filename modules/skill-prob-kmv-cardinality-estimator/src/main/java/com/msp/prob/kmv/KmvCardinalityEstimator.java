package com.msp.prob.kmv;

import java.nio.charset.StandardCharsets;
import java.util.Objects;
import java.util.TreeSet;

/**
 * K-Minimum Values (KMV) distinct cardinality estimator with lossless merge (Pure Java 21).
 */
public final class KmvCardinalityEstimator {

    private final int k;
    private final TreeSet<Double> minHashes = new TreeSet<>();

    public KmvCardinalityEstimator(int k) {
        if (k < 16) throw new IllegalArgumentException("k must be >= 16");
        this.k = k;
    }

    public void offer(String item) {
        Objects.requireNonNull(item, "item");
        offerHash(unitHash(item.getBytes(StandardCharsets.UTF_8)));
    }

    private void offerHash(double u) {
        if (minHashes.size() < k) {
            minHashes.add(u);
        } else if (u < minHashes.last() && minHashes.add(u)) {
            minHashes.pollLast();
        }
    }

    public double estimate() {
        if (minHashes.size() < k) {
            return minHashes.size();
        }
        double kth = minHashes.last();
        return kth == 0.0 ? k : (k - 1.0) / kth;
    }

    public KmvCardinalityEstimator merge(KmvCardinalityEstimator other) {
        Objects.requireNonNull(other, "other");
        KmvCardinalityEstimator merged = new KmvCardinalityEstimator(Math.min(this.k, other.k));
        for (double v : this.minHashes) merged.offerHash(v);
        for (double v : other.minHashes) merged.offerHash(v);
        return merged;
    }

    public int k() { return k; }

    private static double unitHash(byte[] bytes) {
        long h = 0xcbf29ce484222325L;
        for (byte b : bytes) {
            h ^= (b & 0xFFL);
            h *= 0x100000001b3L;
        }
        h ^= (h >>> 30);
        h *= 0xbf58476d1ce4e5b9L;
        h ^= (h >>> 27);
        h *= 0x94d049bb133111ebL;
        h ^= (h >>> 31);
        long positive = h & 0x1FFFFFFFFFFFFFL; // 53 bits
        return (positive + 1.0) / (double) (1L << 53);
    }
}

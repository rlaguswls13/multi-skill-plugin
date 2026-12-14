package com.msp.prob.thetasketch;

import java.nio.charset.StandardCharsets;
import java.util.Objects;
import java.util.TreeSet;

/**
 * Theta Sketch cardinality estimator supporting union, intersection, and set difference (Pure Java 21).
 */
public final class ThetaSketch {

    private final int k;
    private final TreeSet<Long> retained = new TreeSet<>();
    private long theta = Long.MAX_VALUE;

    public ThetaSketch(int k) {
        if (k < 16) throw new IllegalArgumentException("k must be >= 16");
        this.k = k;
    }

    public void update(String item) {
        Objects.requireNonNull(item, "item");
        long hash = hash63(item.getBytes(StandardCharsets.UTF_8));
        addHash(hash);
    }

    private void addHash(long hash) {
        if (hash >= theta) return;
        retained.add(hash);
        if (retained.size() > k) {
            theta = retained.pollLast();
        }
    }

    public double estimate() {
        if (theta == Long.MAX_VALUE) {
            return retained.size();
        }
        double p = (double) theta / (double) Long.MAX_VALUE;
        return retained.size() / p;
    }

    public boolean isExact() {
        return theta == Long.MAX_VALUE;
    }

    public static ThetaSketch union(ThetaSketch a, ThetaSketch b) {
        Objects.requireNonNull(a, "a");
        Objects.requireNonNull(b, "b");
        int targetK = Math.min(a.k, b.k);
        ThetaSketch out = new ThetaSketch(targetK);
        out.theta = Math.min(a.theta, b.theta);
        for (long h : a.retained) if (h < out.theta) out.retained.add(h);
        for (long h : b.retained) if (h < out.theta) out.retained.add(h);
        while (out.retained.size() > targetK) {
            out.theta = out.retained.pollLast();
        }
        return out;
    }

    public static ThetaSketch intersection(ThetaSketch a, ThetaSketch b) {
        Objects.requireNonNull(a, "a");
        Objects.requireNonNull(b, "b");
        ThetaSketch out = new ThetaSketch(Math.min(a.k, b.k));
        out.theta = Math.min(a.theta, b.theta);
        for (long h : a.retained) {
            if (h < out.theta && b.retained.contains(h)) {
                out.retained.add(h);
            }
        }
        return out;
    }

    public static ThetaSketch difference(ThetaSketch a, ThetaSketch b) {
        Objects.requireNonNull(a, "a");
        Objects.requireNonNull(b, "b");
        ThetaSketch out = new ThetaSketch(Math.min(a.k, b.k));
        out.theta = Math.min(a.theta, b.theta);
        for (long h : a.retained) {
            if (h < out.theta && !b.retained.contains(h)) {
                out.retained.add(h);
            }
        }
        return out;
    }

    private static long hash63(byte[] bytes) {
        long h = 0xcbf29ce484222325L;
        for (byte b : bytes) {
            h ^= (b & 0xFFL);
            h *= 0x100000001b3L;
        }
        // SplitMix64 finalizer
        h ^= (h >>> 30);
        h *= 0xbf58476d1ce4e5b9L;
        h ^= (h >>> 27);
        h *= 0x94d049bb133111ebL;
        h ^= (h >>> 31);
        return h & Long.MAX_VALUE;
    }
}

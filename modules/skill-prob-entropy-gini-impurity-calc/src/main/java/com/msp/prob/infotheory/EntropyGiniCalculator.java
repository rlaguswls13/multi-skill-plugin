package com.msp.prob.infotheory;

import java.util.List;
import java.util.Objects;

/**
 * Pure Java 21 Shannon entropy, Gini impurity, and Information Gain (IG) calculator.
 */
public final class EntropyGiniCalculator {

    private EntropyGiniCalculator() {
    }

    public static double shannonEntropyBits(long[] counts) {
        Objects.requireNonNull(counts, "counts must not be null");
        long total = sum(counts);
        if (total == 0) return 0.0;
        double entropy = 0.0;
        double ln2 = Math.log(2.0);
        for (long c : counts) {
            if (c > 0) {
                double p = (double) c / total;
                entropy -= p * (Math.log(p) / ln2);
            }
        }
        return entropy;
    }

    public static double giniImpurity(long[] counts) {
        Objects.requireNonNull(counts, "counts must not be null");
        long total = sum(counts);
        if (total == 0) return 0.0;
        double sumSq = 0.0;
        for (long c : counts) {
            if (c > 0) {
                double p = (double) c / total;
                sumSq += p * p;
            }
        }
        return 1.0 - sumSq;
    }

    public static double informationGainBits(long[] parentCounts, List<long[]> childSplits) {
        double parentEntropy = shannonEntropyBits(parentCounts);
        long parentTotal = sum(parentCounts);
        if (parentTotal == 0) return 0.0;
        double weightedChild = 0.0;
        for (long[] split : childSplits) {
            long childTotal = sum(split);
            if (childTotal > 0) {
                weightedChild += ((double) childTotal / parentTotal) * shannonEntropyBits(split);
            }
        }
        return parentEntropy - weightedChild;
    }

    private static long sum(long[] arr) {
        long s = 0;
        for (long v : arr) {
            if (v < 0) throw new IllegalArgumentException("Counts must be non-negative");
            s += v;
        }
        return s;
    }
}

package com.msp.prob.zipf;

import java.util.Arrays;
import java.util.Objects;
import java.util.Random;

/**
 * Generates discrete Zipfian (power-law) ranks in {@code [0, itemCount - 1]} with exponent {@code s > 0}
 * using precomputed CDF and binary search for O(log N) sampling.
 */
public final class ZipfianGenerator {

    private final int itemCount;
    private final double exponent;
    private final double[] cdf;
    private final Random random;

    public ZipfianGenerator(int itemCount, double exponent, Random random) {
        if (itemCount <= 0) throw new IllegalArgumentException("itemCount must be positive");
        if (Double.isNaN(exponent) || exponent <= 0.0) throw new IllegalArgumentException("exponent must be positive");
        this.itemCount = itemCount;
        this.exponent = exponent;
        this.random = Objects.requireNonNull(random, "random");
        this.cdf = new double[itemCount];
        double sum = 0.0;
        for (int i = 1; i <= itemCount; i++) {
            sum += 1.0 / Math.pow(i, exponent);
            cdf[i - 1] = sum;
        }
        for (int i = 0; i < itemCount; i++) {
            cdf[i] /= sum;
        }
        cdf[itemCount - 1] = 1.0;
    }

    public int nextIndex() {
        double u = random.nextDouble();
        int idx = Arrays.binarySearch(cdf, u);
        if (idx < 0) idx = -idx - 1;
        return Math.min(idx, itemCount - 1);
    }

    public double probabilityOf(int zeroBasedIndex) {
        if (zeroBasedIndex < 0 || zeroBasedIndex >= itemCount) {
            throw new IllegalArgumentException("Index out of bounds: " + zeroBasedIndex);
        }
        return zeroBasedIndex == 0 ? cdf[0] : cdf[zeroBasedIndex] - cdf[zeroBasedIndex - 1];
    }

    public int itemCount() { return itemCount; }
    public double exponent() { return exponent; }
}

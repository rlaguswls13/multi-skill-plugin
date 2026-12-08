package com.msp.fin.allocator;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * Penny-exact money allocator that splits minor-unit {@code long} or {@link BigDecimal}
 * amounts evenly or by arbitrary ratio weights using the Largest Remainder Method (Hamilton's method),
 * guaranteeing that {@code sum(allocations) == originalAmount} without losing or creating a single penny/won.
 */
public final class MoneyAllocator {

    private MoneyAllocator() {
    }

    /**
     * Splits {@code minorUnits} evenly into {@code parts} buckets.
     * Remainder minor units are distributed 1 each to the first {@code |remainder|} buckets,
     * preserving the sign of {@code minorUnits}.
     */
    public static long[] allocateEvenly(long minorUnits, int parts) {
        if (parts <= 0) {
            throw new IllegalArgumentException("Parts must be positive: " + parts);
        }
        long base = minorUnits / parts;
        long remainder = minorUnits % parts; // same sign as minorUnits in Java
        int step = remainder >= 0 ? 1 : -1;
        long absRemainder = Math.abs(remainder);

        long[] result = new long[parts];
        for (int i = 0; i < parts; i++) {
            result[i] = base + (i < absRemainder ? step : 0);
        }
        return result;
    }

    /**
     * Splits a {@link BigDecimal} amount evenly into {@code parts} buckets at exact {@code scale}.
     */
    public static List<BigDecimal> allocateEvenly(BigDecimal amount, int parts, int scale) {
        Objects.requireNonNull(amount, "Amount must not be null");
        if (parts <= 0) {
            throw new IllegalArgumentException("Parts must be positive: " + parts);
        }
        if (scale < 0) {
            throw new IllegalArgumentException("Scale must be non-negative: " + scale);
        }
        BigInteger minorUnits = toExactMinorUnits(amount, scale);
        BigInteger partsBig = BigInteger.valueOf(parts);
        BigInteger[] divRem = minorUnits.divideAndRemainder(partsBig);
        BigInteger base = divRem[0];
        BigInteger rem = divRem[1];
        BigInteger step = rem.signum() >= 0 ? BigInteger.ONE : BigInteger.ONE.negate();
        int absRem = rem.abs().intValueExact();

        List<BigDecimal> result = new ArrayList<>(parts);
        for (int i = 0; i < parts; i++) {
            BigInteger share = i < absRem ? base.add(step) : base;
            result.add(new BigDecimal(share, scale));
        }
        return List.copyOf(result);
    }

    /**
     * Splits {@code minorUnits} according to non-negative {@code weights} using the
     * Largest Remainder Method (Hamilton's method). Tie-breaking is deterministic by lowest index.
     */
    public static long[] allocateByRatios(long minorUnits, long... weights) {
        if (weights == null || weights.length == 0) {
            throw new IllegalArgumentException("Weights must not be null or empty");
        }
        BigInteger[] weightBigs = new BigInteger[weights.length];
        BigInteger totalWeight = BigInteger.ZERO;
        for (int i = 0; i < weights.length; i++) {
            if (weights[i] < 0) {
                throw new IllegalArgumentException("Weight at index " + i + " must be non-negative: " + weights[i]);
            }
            weightBigs[i] = BigInteger.valueOf(weights[i]);
            totalWeight = totalWeight.add(weightBigs[i]);
        }
        if (totalWeight.signum() <= 0) {
            throw new IllegalArgumentException("Sum of weights must be strictly positive");
        }

        BigInteger[] allocated = allocateBigIntegerByWeights(BigInteger.valueOf(minorUnits), weightBigs, totalWeight);
        long[] result = new long[weights.length];
        for (int i = 0; i < weights.length; i++) {
            result[i] = allocated[i].longValueExact();
        }
        return result;
    }

    /**
     * Splits a {@link BigDecimal} amount according to non-negative {@link BigDecimal} weights
     * at exact {@code scale} using exact rational Largest Remainder Method.
     */
    public static List<BigDecimal> allocateByRatios(BigDecimal amount, List<BigDecimal> weights, int scale) {
        Objects.requireNonNull(amount, "Amount must not be null");
        if (weights == null || weights.isEmpty()) {
            throw new IllegalArgumentException("Weights must not be null or empty");
        }
        if (scale < 0) {
            throw new IllegalArgumentException("Scale must be non-negative: " + scale);
        }

        int maxWeightScale = 0;
        for (int i = 0; i < weights.size(); i++) {
            BigDecimal w = Objects.requireNonNull(weights.get(i), "Weight at index " + i + " must not be null");
            if (w.signum() < 0) {
                throw new IllegalArgumentException("Weight at index " + i + " must be non-negative: " + w);
            }
            if (w.scale() > maxWeightScale) {
                maxWeightScale = w.scale();
            }
        }

        BigInteger[] weightBigs = new BigInteger[weights.size()];
        BigInteger totalWeight = BigInteger.ZERO;
        for (int i = 0; i < weights.size(); i++) {
            BigInteger scaled = weights.get(i).movePointRight(maxWeightScale).toBigIntegerExact();
            weightBigs[i] = scaled;
            totalWeight = totalWeight.add(scaled);
        }
        if (totalWeight.signum() <= 0) {
            throw new IllegalArgumentException("Sum of weights must be strictly positive");
        }

        BigInteger minorUnits = toExactMinorUnits(amount, scale);
        BigInteger[] allocated = allocateBigIntegerByWeights(minorUnits, weightBigs, totalWeight);

        List<BigDecimal> result = new ArrayList<>(weights.size());
        for (BigInteger share : allocated) {
            result.add(new BigDecimal(share, scale));
        }
        return List.copyOf(result);
    }

    private static BigInteger[] allocateBigIntegerByWeights(
            BigInteger minorUnits, BigInteger[] weights, BigInteger totalWeight) {
        int n = weights.length;
        BigInteger[] bases = new BigInteger[n];
        BigInteger[] absRemainders = new BigInteger[n];
        BigInteger sumBases = BigInteger.ZERO;

        for (int i = 0; i < n; i++) {
            BigInteger numerator = minorUnits.multiply(weights[i]);
            BigInteger[] divRem = numerator.divideAndRemainder(totalWeight);
            bases[i] = divRem[0];
            absRemainders[i] = divRem[1].abs();
            sumBases = sumBases.add(bases[i]);
        }

        BigInteger diff = minorUnits.subtract(sumBases);
        int leftover = diff.abs().intValueExact();
        if (leftover > 0) {
            BigInteger step = diff.signum() >= 0 ? BigInteger.ONE : BigInteger.ONE.negate();
            Integer[] indices = new Integer[n];
            for (int i = 0; i < n; i++) {
                indices[i] = i;
            }
            Arrays.sort(indices, Comparator
                    .comparing((Integer idx) -> absRemainders[idx], Comparator.reverseOrder())
                    .thenComparingInt(Integer::intValue));

            for (int k = 0; k < leftover; k++) {
                int target = indices[k];
                bases[target] = bases[target].add(step);
            }
        }
        return bases;
    }

    private static BigInteger toExactMinorUnits(BigDecimal amount, int scale) {
        try {
            return amount.movePointRight(scale).toBigIntegerExact();
        } catch (ArithmeticException ex) {
            throw new IllegalArgumentException(
                    "Amount " + amount + " has more fractional digits than target scale " + scale, ex);
        }
    }
}

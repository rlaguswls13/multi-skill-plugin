package com.msp.test.boundary;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Generates standard Boundary Value Analysis (BVA) test vectors for numeric ranges
 * ({@code min-1, min, min+1, mid, max-1, max, max+1}) and string lengths.
 */
public final class BoundaryValueGenerator {

    private BoundaryValueGenerator() {}

    public static List<Long> longBoundaries(long minInclusive, long maxInclusive) {
        if (maxInclusive < minInclusive) throw new IllegalArgumentException("max must be >= min");
        Set<Long> vals = new LinkedHashSet<>();
        if (minInclusive > Long.MIN_VALUE) vals.add(minInclusive - 1);
        vals.add(minInclusive);
        if (minInclusive < Long.MAX_VALUE) vals.add(minInclusive + 1);
        vals.add(minInclusive + (maxInclusive - minInclusive) / 2);
        if (maxInclusive > Long.MIN_VALUE) vals.add(maxInclusive - 1);
        vals.add(maxInclusive);
        if (maxInclusive < Long.MAX_VALUE) vals.add(maxInclusive + 1);
        return new ArrayList<>(vals);
    }

    public static List<String> stringLengthBoundaries(int minLen, int maxLen, char fillChar) {
        if (minLen < 0 || maxLen < minLen) throw new IllegalArgumentException("Invalid length bounds");
        Set<Integer> lengths = new LinkedHashSet<>();
        if (minLen > 0) lengths.add(minLen - 1);
        lengths.add(minLen);
        if (minLen + 1 <= maxLen) lengths.add(minLen + 1);
        if (maxLen > minLen) lengths.add(maxLen - 1);
        lengths.add(maxLen);
        lengths.add(maxLen + 1);

        List<String> out = new ArrayList<>(lengths.size());
        for (int len : lengths) {
            out.add(String.valueOf(fillChar).repeat(len));
        }
        return out;
    }
}

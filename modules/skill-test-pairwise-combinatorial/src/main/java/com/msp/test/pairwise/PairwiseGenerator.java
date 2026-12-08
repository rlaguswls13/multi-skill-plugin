package com.msp.test.pairwise;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Deterministic All-Pairs (2-Way) combinatorial test case generator using the
 * In-Parameter-Order (IPO) algorithm.
 * <p>
 * Minimizes test matrix size dramatically compared to full Cartesian products while
 * mathematically guaranteeing 100% coverage of every pair of parameter values across all N factors.
 */
public final class PairwiseGenerator {

    private static final int UNASSIGNED = -1;

    private PairwiseGenerator() {
    }

    /**
     * Generates a minimal All-Pairs (2-Way) test suite from an ordered map of parameter names to value lists.
     */
    public static List<TestCase> generate(Map<String, List<?>> parameterMap) {
        Objects.requireNonNull(parameterMap, "parameterMap must not be null");
        List<ParameterFactor> factors = new ArrayList<>(parameterMap.size());
        for (Map.Entry<String, List<?>> entry : parameterMap.entrySet()) {
            factors.add(ParameterFactor.ofList(entry.getKey(), entry.getValue()));
        }
        return generate(factors);
    }

    /**
     * Generates a minimal All-Pairs (2-Way) test suite for the provided factors.
     */
    public static List<TestCase> generate(List<ParameterFactor> factors) {
        validateFactors(factors);

        int n = factors.size();
        if (n == 1) {
            ParameterFactor single = factors.get(0);
            List<TestCase> result = new ArrayList<>(single.values().size());
            for (Object val : single.values()) {
                Map<String, Object> map = new LinkedHashMap<>();
                map.put(single.name(), val);
                result.add(new TestCase(map));
            }
            return List.copyOf(result);
        }

        // Sort factor indices by descending domain size for more compact IPO suites
        Integer[] order = new Integer[n];
        for (int i = 0; i < n; i++) {
            order[i] = i;
        }
        Arrays.sort(order, Comparator.comparingInt((Integer idx) -> factors.get(idx).values().size()).reversed());

        ParameterFactor[] ordered = new ParameterFactor[n];
        for (int i = 0; i < n; i++) {
            ordered[i] = factors.get(order[i]);
        }

        // Step 1: Cartesian product of the two largest factors
        List<int[]> rows = new ArrayList<>();
        int size0 = ordered[0].values().size();
        int size1 = ordered[1].values().size();
        for (int v0 = 0; v0 < size0; v0++) {
            for (int v1 = 0; v1 < size1; v1++) {
                int[] row = new int[n];
                Arrays.fill(row, UNASSIGNED);
                row[0] = v0;
                row[1] = v1;
                rows.add(row);
            }
        }

        // Step 2: IPO Horizontal + Vertical growth for each remaining parameter
        for (int param = 2; param < n; param++) {
            int paramSize = ordered[param].values().size();
            Set<PairKey> uncovered = new LinkedHashSet<>();
            for (int prev = 0; prev < param; prev++) {
                int prevSize = ordered[prev].values().size();
                for (int pv = 0; pv < prevSize; pv++) {
                    for (int iv = 0; iv < paramSize; iv++) {
                        uncovered.add(new PairKey(prev, pv, iv));
                    }
                }
            }

            // Horizontal growth: extend existing rows greedily
            int[] valueUsage = new int[paramSize];
            for (int[] row : rows) {
                int bestVal = 0;
                int bestGain = -1;
                for (int iv = 0; iv < paramSize; iv++) {
                    int gain = 0;
                    for (int prev = 0; prev < param; prev++) {
                        if (uncovered.contains(new PairKey(prev, row[prev], iv))) {
                            gain++;
                        }
                    }
                    if (gain > bestGain || (gain == bestGain && valueUsage[iv] < valueUsage[bestVal])) {
                        bestGain = gain;
                        bestVal = iv;
                    }
                }
                row[param] = bestVal;
                valueUsage[bestVal]++;
                for (int prev = 0; prev < param; prev++) {
                    uncovered.remove(new PairKey(prev, row[prev], bestVal));
                }
            }

            // Vertical growth: add minimal new rows to cover all remaining pairs
            List<int[]> verticalRows = new ArrayList<>();
            while (!uncovered.isEmpty()) {
                Iterator<PairKey> it = uncovered.iterator();
                PairKey pair = it.next();
                it.remove();

                int[] targetRow = null;
                for (int[] vRow : verticalRows) {
                    if (vRow[param] == pair.currVal()
                            && (vRow[pair.prevParam()] == UNASSIGNED || vRow[pair.prevParam()] == pair.prevVal())) {
                        targetRow = vRow;
                        break;
                    }
                }

                if (targetRow == null) {
                    targetRow = new int[n];
                    Arrays.fill(targetRow, UNASSIGNED);
                    targetRow[param] = pair.currVal();
                    verticalRows.add(targetRow);
                }
                targetRow[pair.prevParam()] = pair.prevVal();
            }

            // Fill remaining don't-care slots in vertical rows deterministically
            for (int r = 0; r < verticalRows.size(); r++) {
                int[] vRow = verticalRows.get(r);
                for (int prev = 0; prev < param; prev++) {
                    if (vRow[prev] == UNASSIGNED) {
                        vRow[prev] = (r + prev) % ordered[prev].values().size();
                    }
                }
                rows.add(vRow);
            }
        }

        // Map internal ordered positions back to original parameter order
        int[] inverseOrder = new int[n];
        for (int orderedPos = 0; orderedPos < n; orderedPos++) {
            inverseOrder[order[orderedPos]] = orderedPos;
        }

        List<TestCase> result = new ArrayList<>(rows.size());
        for (int[] row : rows) {
            Map<String, Object> assignments = new LinkedHashMap<>(n * 2);
            for (int origIdx = 0; origIdx < n; origIdx++) {
                ParameterFactor factor = factors.get(origIdx);
                int valIdx = row[inverseOrder[origIdx]];
                assignments.put(factor.name(), factor.values().get(valIdx));
            }
            result.add(new TestCase(assignments));
        }
        return List.copyOf(result);
    }

    /**
     * Verifies whether the given test suite achieves 100% 2-way pair coverage across all factor pairs.
     */
    public static boolean verifyFullPairCoverage(List<ParameterFactor> factors, List<TestCase> testCases) {
        validateFactors(factors);
        Objects.requireNonNull(testCases, "testCases must not be null");
        return countCoveredPairs(factors, testCases) == countTotalPairs(factors);
    }

    /**
     * Returns the total number of distinct 2-way parameter-value pairs across all factor combinations.
     */
    public static long countTotalPairs(List<ParameterFactor> factors) {
        validateFactors(factors);
        long total = 0;
        for (int i = 0; i < factors.size(); i++) {
            for (int j = i + 1; j < factors.size(); j++) {
                total += (long) factors.get(i).values().size() * factors.get(j).values().size();
            }
        }
        return total;
    }

    /**
     * Counts how many distinct 2-way parameter-value pairs are covered by {@code testCases}.
     */
    public static long countCoveredPairs(List<ParameterFactor> factors, List<TestCase> testCases) {
        validateFactors(factors);
        Objects.requireNonNull(testCases, "testCases must not be null");
        Set<String> covered = new HashSet<>();
        for (TestCase tc : testCases) {
            for (int i = 0; i < factors.size(); i++) {
                String nameI = factors.get(i).name();
                Object valI = tc.get(nameI);
                for (int j = i + 1; j < factors.size(); j++) {
                    String nameJ = factors.get(j).name();
                    Object valJ = tc.get(nameJ);
                    covered.add(i + "=" + valI + "|" + j + "=" + valJ);
                }
            }
        }
        return covered.size();
    }

    /**
     * Returns the full Cartesian product size for comparison against pairwise reduction.
     */
    public static long cartesianProductSize(List<ParameterFactor> factors) {
        validateFactors(factors);
        long product = 1;
        for (ParameterFactor factor : factors) {
            product = Math.multiplyExact(product, factor.values().size());
        }
        return product;
    }

    private static void validateFactors(List<ParameterFactor> factors) {
        Objects.requireNonNull(factors, "factors must not be null");
        if (factors.isEmpty()) {
            throw new IllegalArgumentException("At least one ParameterFactor is required");
        }
        Set<String> seenNames = new HashSet<>();
        for (ParameterFactor factor : factors) {
            Objects.requireNonNull(factor, "ParameterFactor element must not be null");
            if (!seenNames.add(factor.name())) {
                throw new IllegalArgumentException("Duplicate factor name: " + factor.name());
            }
        }
    }

    private record PairKey(int prevParam, int prevVal, int currVal) {
    }
}

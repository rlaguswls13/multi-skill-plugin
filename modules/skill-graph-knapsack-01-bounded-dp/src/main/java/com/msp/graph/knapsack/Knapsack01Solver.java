package com.msp.graph.knapsack;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Exact 0/1 Knapsack dynamic programming solver returning maximum total value,
 * total weight used, and the reconstructed list of chosen items.
 */
public final class Knapsack01Solver {

    public record Item(String id, int weight, long value) {
        public Item {
            Objects.requireNonNull(id, "id");
            if (weight < 0 || value < 0) throw new IllegalArgumentException("weight and value must be non-negative");
        }
    }

    public record Solution(long maxValue, int totalWeight, List<Item> selectedItems) {
        public Solution { selectedItems = List.copyOf(selectedItems); }
    }

    private Knapsack01Solver() {}

    public static Solution solve(List<Item> items, int capacity) {
        Objects.requireNonNull(items, "items");
        if (capacity < 0) throw new IllegalArgumentException("capacity must be non-negative");
        int n = items.size();
        long[][] dp = new long[n + 1][capacity + 1];

        for (int i = 1; i <= n; i++) {
            Item it = items.get(i - 1);
            for (int w = 0; w <= capacity; w++) {
                dp[i][w] = dp[i - 1][w];
                if (it.weight() <= w) {
                    long cand = dp[i - 1][w - it.weight()] + it.value();
                    if (cand > dp[i][w]) dp[i][w] = cand;
                }
            }
        }

        List<Item> chosen = new ArrayList<>();
        int w = capacity;
        int usedWeight = 0;
        for (int i = n; i >= 1; i--) {
            if (dp[i][w] != dp[i - 1][w]) {
                Item it = items.get(i - 1);
                chosen.add(it);
                w -= it.weight();
                usedWeight += it.weight();
            }
        }
        Collections.reverse(chosen);
        return new Solution(dp[n][capacity], usedWeight, chosen);
    }
}

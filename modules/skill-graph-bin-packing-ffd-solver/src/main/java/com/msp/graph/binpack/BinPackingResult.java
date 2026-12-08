package com.msp.graph.binpack;

import java.util.List;
import java.util.Objects;

/**
 * Immutable summary of a 1D First-Fit Decreasing (FFD) bin-packing allocation.
 *
 * @param binCapacity        uniform capacity per bin
 * @param bins               immutable list of packed bins
 * @param averageUtilization mean utilization ratio across all opened bins ({@code 0.0} if empty)
 * @param totalUsedCapacity  sum of sizes of all packed items
 * @param <T>                payload type
 */
public record BinPackingResult<T>(
        double binCapacity,
        List<PackedBin<T>> bins,
        double averageUtilization,
        double totalUsedCapacity) {

    public BinPackingResult {
        if (!Double.isFinite(binCapacity) || binCapacity <= 0.0) {
            throw new IllegalArgumentException("binCapacity must be finite and positive, got: " + binCapacity);
        }
        Objects.requireNonNull(bins, "bins must not be null");
        bins = List.copyOf(bins);
    }

    /**
     * Number of bins allocated.
     */
    public int binCount() {
        return bins.size();
    }

    /**
     * Overall utilization ratio across total allocated bin capacity ({@code totalUsed / (binCount * binCapacity)}).
     */
    public double overallUtilization() {
        if (bins.isEmpty()) {
            return 0.0;
        }
        return Math.min(1.0, totalUsedCapacity / (bins.size() * binCapacity));
    }
}

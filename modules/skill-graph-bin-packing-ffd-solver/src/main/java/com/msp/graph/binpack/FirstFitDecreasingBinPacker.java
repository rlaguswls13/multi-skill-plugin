package com.msp.graph.binpack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * 1D First-Fit Decreasing (FFD) bin-packing solver for server, container, and batch capacity allocation.
 *
 * <p>Sorts items in descending order of size and assigns each item to the earliest existing bin
 * with sufficient remaining capacity, opening a new bin only when necessary.
 * Rejects any oversized item whose size exceeds {@code binCapacity}.
 */
public final class FirstFitDecreasingBinPacker {

    private static final double RELATIVE_EPSILON = 1e-9;

    private FirstFitDecreasingBinPacker() {
    }

    /**
     * Packs {@code items} into uniform bins of capacity {@code binCapacity} using First-Fit Decreasing.
     *
     * @param items       items to allocate (non-null, no null elements)
     * @param binCapacity positive finite capacity per bin
     * @param <T>         payload type
     * @return immutable {@link BinPackingResult}
     * @throws IllegalArgumentException if {@code binCapacity <= 0}, non-finite, or any item exceeds {@code binCapacity}
     */
    public static <T> BinPackingResult<T> pack(List<PackItem<T>> items, double binCapacity) {
        Objects.requireNonNull(items, "Items list must not be null");
        if (!Double.isFinite(binCapacity) || binCapacity <= 0.0) {
            throw new IllegalArgumentException("Bin capacity must be finite and positive, got: " + binCapacity);
        }
        if (items.isEmpty()) {
            return new BinPackingResult<>(binCapacity, List.of(), 0.0, 0.0);
        }

        List<PackItem<T>> sorted = new ArrayList<>(items.size());
        for (PackItem<T> item : items) {
            Objects.requireNonNull(item, "Item element must not be null");
            if (item.size() > binCapacity) {
                throw new IllegalArgumentException(
                        "Oversized item '" + item.item() + "' with size " + item.size()
                                + " exceeds bin capacity " + binCapacity);
            }
            sorted.add(item);
        }

        // Stable sort descending by size
        sorted.sort(Comparator.comparingDouble((PackItem<T> p) -> p.size()).reversed());

        double tolerance = RELATIVE_EPSILON * Math.max(1.0, binCapacity);
        List<MutableBin<T>> openBins = new ArrayList<>();
        double totalUsed = 0.0;

        for (PackItem<T> item : sorted) {
            MutableBin<T> targetBin = null;
            for (MutableBin<T> bin : openBins) {
                if (bin.used + item.size() <= binCapacity + tolerance) {
                    targetBin = bin;
                    break;
                }
            }
            if (targetBin == null) {
                targetBin = new MutableBin<>();
                openBins.add(targetBin);
            }
            targetBin.items.add(item);
            targetBin.used = Math.min(binCapacity, targetBin.used + item.size());
            totalUsed += item.size();
        }

        List<PackedBin<T>> packedBins = new ArrayList<>(openBins.size());
        double utilizationSum = 0.0;
        for (int i = 0; i < openBins.size(); i++) {
            MutableBin<T> bin = openBins.get(i);
            PackedBin<T> packed = new PackedBin<>(i, binCapacity, bin.items, bin.used);
            packedBins.add(packed);
            utilizationSum += packed.utilizationRatio();
        }
        double avgUtilization = utilizationSum / packedBins.size();
        return new BinPackingResult<>(binCapacity, packedBins, avgUtilization, totalUsed);
    }

    private static final class MutableBin<T> {
        final List<PackItem<T>> items = new ArrayList<>();
        double used = 0.0;
    }
}

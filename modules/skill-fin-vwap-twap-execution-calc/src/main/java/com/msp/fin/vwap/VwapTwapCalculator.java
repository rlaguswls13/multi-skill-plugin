package com.msp.fin.vwap;

import java.util.List;
import java.util.Objects;

/**
 * Pure Java VWAP, TWAP, and basis-points execution slippage calculator.
 */
public final class VwapTwapCalculator {

    public record TradeSlice(double price, double volume, long durationMillis) {}

    private VwapTwapCalculator() {
    }

    public static double vwap(List<TradeSlice> slices) {
        Objects.requireNonNull(slices, "slices");
        double pvSum = 0.0;
        double volSum = 0.0;
        for (TradeSlice s : slices) {
            if (s.volume() < 0) throw new IllegalArgumentException("volume must be >= 0");
            pvSum += s.price() * s.volume();
            volSum += s.volume();
        }
        if (volSum == 0.0) throw new IllegalArgumentException("Total volume must be > 0");
        return pvSum / volSum;
    }

    public static double twap(List<TradeSlice> slices) {
        Objects.requireNonNull(slices, "slices");
        double ptSum = 0.0;
        long timeSum = 0L;
        for (TradeSlice s : slices) {
            if (s.durationMillis() <= 0) throw new IllegalArgumentException("durationMillis must be > 0");
            ptSum += s.price() * s.durationMillis();
            timeSum += s.durationMillis();
        }
        if (timeSum == 0L) throw new IllegalArgumentException("Total duration must be > 0");
        return ptSum / timeSum;
    }

    /** Execution slippage in basis points (bps). Positive means worse than benchmark for a BUY order. */
    public static double slippageBps(double executedPrice, double benchmarkPrice, boolean isBuy) {
        if (benchmarkPrice <= 0.0) throw new IllegalArgumentException("benchmarkPrice must be > 0");
        double diff = isBuy ? (executedPrice - benchmarkPrice) : (benchmarkPrice - executedPrice);
        return (diff / benchmarkPrice) * 10_000.0;
    }
}

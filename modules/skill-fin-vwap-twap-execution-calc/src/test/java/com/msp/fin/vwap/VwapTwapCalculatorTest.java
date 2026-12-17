package com.msp.fin.vwap;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class VwapTwapCalculatorTest {

    @Test
    void computesVwapAndTwapAccurately() {
        var slices = List.of(
                new VwapTwapCalculator.TradeSlice(100.0, 10.0, 1000L),
                new VwapTwapCalculator.TradeSlice(110.0, 30.0, 3000L)
        );
        assertEquals(107.5, VwapTwapCalculator.vwap(slices), 1e-9);
        assertEquals(107.5, VwapTwapCalculator.twap(slices), 1e-9);
    }

    @Test
    void computesBuyAndSellSlippageInBasisPoints() {
        assertEquals(50.0, VwapTwapCalculator.slippageBps(100.5, 100.0, true), 1e-9);
        assertEquals(-50.0, VwapTwapCalculator.slippageBps(100.5, 100.0, false), 1e-9);
    }

    @Test
    void rejectsZeroVolumeOrZeroBenchmark() {
        assertThrows(IllegalArgumentException.class, () -> VwapTwapCalculator.vwap(List.of()));
        assertThrows(IllegalArgumentException.class, () -> VwapTwapCalculator.slippageBps(100, 0, true));
    }
}

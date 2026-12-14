package com.msp.prob.linearcounting;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class LinearCountingSketchTest {

    @Test
    void estimatesDistinctElementsAccurately() {
        var lc = new LinearCountingSketch(16_384);
        for (int i = 0; i < 5_000; i++) {
            lc.add("u-" + i);
            lc.add("u-" + i);
        }
        double est = lc.estimate();
        assertTrue(Math.abs(est - 5_000.0) / 5_000.0 < 0.05, "LC est=" + est);
        assertTrue(lc.loadFactor() > 0.2 && lc.loadFactor() < 0.4);
    }

    @Test
    void mergesTwoBitmapsLosslessly() {
        var a = new LinearCountingSketch(8192);
        var b = new LinearCountingSketch(8192);
        for (int i = 0; i < 1500; i++) a.add("id-" + i);
        for (int i = 1000; i < 2500; i++) b.add("id-" + i);

        double est = a.merge(b).estimate();
        assertTrue(Math.abs(est - 2500.0) / 2500.0 < 0.06, "Merged LC est=" + est);
    }

    @Test
    void returnsZeroForEmptySketch() {
        var lc = new LinearCountingSketch(256);
        assertEquals(0.0, lc.estimate(), 1e-9);
    }

    @Test
    void rejectsMergingDifferentBitSizes() {
        var a = new LinearCountingSketch(256);
        var b = new LinearCountingSketch(512);
        assertThrows(IllegalArgumentException.class, () -> a.merge(b));
    }

    @Test
    void rejectsTinyBitSize() {
        assertThrows(IllegalArgumentException.class, () -> new LinearCountingSketch(16));
    }
}

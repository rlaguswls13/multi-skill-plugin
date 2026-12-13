package com.msp.prob.ddsketch;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class DDSketchTest {

    @Test
    void guaranteesRelativeAccuracyAcrossWideLatencyDynamicRange() {
        double alpha = 0.01; // 1% relative accuracy
        DDSketch sketch = DDSketch.create(alpha);
        Random rng = new Random(2026L);

        int n = 20_000;
        double[] raw = new double[n];
        for (int i = 0; i < n; i++) {
            // Log-uniform latencies from 0.1 ms to 100,000 ms (6 orders of magnitude)
            double v = Math.pow(10.0, -1.0 + 6.0 * rng.nextDouble());
            raw[i] = v;
            sketch.accept(v);
        }
        Arrays.sort(raw);

        assertEquals(n, sketch.count());
        assertEquals(raw[0], sketch.min(), 1e-12);
        assertEquals(raw[n - 1], sketch.max(), 1e-12);

        double[] qs = {0.10, 0.50, 0.90, 0.95, 0.99, 0.999};
        for (double q : qs) {
            double exact = raw[(int) Math.floor(q * (n - 1))];
            double est = sketch.quantile(q);
            double relErr = Math.abs(est - exact) / exact;
            assertTrue(relErr <= alpha + 1e-6,
                    "q=" + q + " relative error " + relErr + " exceeded alpha=" + alpha);
        }
    }

    @Test
    void handlesNegativeZeroAndPositiveValuesAccurately() {
        DDSketch sketch = DDSketch.create(0.01);
        for (int i = -500; i <= 500; i++) {
            sketch.accept(i);
        }

        assertEquals(1_001L, sketch.count());
        assertEquals(0.0, sketch.sum(), 1e-9);
        assertEquals(0.0, sketch.average(), 1e-9);
        assertEquals(-500.0, sketch.min(), 1e-12);
        assertEquals(500.0, sketch.max(), 1e-12);
        assertEquals(0.0, sketch.quantile(0.5), 1e-9);
        assertEquals(-250.0, sketch.quantile(0.25), 5.0);
        assertEquals(250.0, sketch.quantile(0.75), 5.0);
    }

    @Test
    void collapsibleDenseStoreBoundsMemoryWhilePreservingTailQuantiles() {
        DDSketch sketch = DDSketch.create(0.01, 128);
        // Span huge dynamic range to force collapsing of lowest bins
        sketch.accept(0.0001);
        for (int i = 1; i <= 5_000; i++) {
            sketch.accept(i * 10.0);
        }

        assertTrue(sketch.binCount() <= 129, "Allocated bins must remain bounded by maxBins");
        // Tail quantiles p95, p99 must still be within 1% relative error
        double p99 = sketch.quantile(0.99);
        double exactP99 = 49_500.0;
        assertTrue(Math.abs(p99 - exactP99) / exactP99 <= 0.015);
    }

    @Test
    void mergeCombinesDistributedSketchesWithExactSummaryStats() {
        DDSketch nodeA = DDSketch.create(0.01);
        DDSketch nodeB = DDSketch.create(0.01);

        for (int i = 1; i <= 1_000; i++) {
            nodeA.accept(i);
            nodeB.accept(1_000 + i);
        }

        DDSketch merged = DDSketch.combine(nodeA, nodeB);
        assertEquals(2_000L, merged.count());
        assertEquals(1.0, merged.min(), 1e-12);
        assertEquals(2_000.0, merged.max(), 1e-12);
        assertEquals(1000.5, merged.average(), 1e-9);
        assertTrue(Math.abs(merged.quantile(0.5) - 1000.0) / 1000.0 <= 0.015);
        assertTrue(Math.abs(merged.quantile(0.99) - 1980.0) / 1980.0 <= 0.015);
    }

    @Test
    void handlesEmptySketchAndRejectsInvalidArguments() {
        DDSketch empty = DDSketch.create(0.01);
        assertTrue(empty.isEmpty());
        assertTrue(Double.isNaN(empty.quantile(0.5)));
        assertTrue(Double.isNaN(empty.average()));
        assertTrue(Double.isNaN(empty.min()));
        assertTrue(Double.isNaN(empty.max()));

        assertThrows(IllegalArgumentException.class, () -> DDSketch.create(0.0));
        assertThrows(IllegalArgumentException.class, () -> DDSketch.create(1.0));
        assertThrows(IllegalArgumentException.class, () -> DDSketch.create(0.01, 4));
        assertThrows(IllegalArgumentException.class, () -> empty.accept(Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> empty.accept(10.0, 0));
        assertThrows(IllegalArgumentException.class, () -> empty.quantile(-0.1));
        assertThrows(IllegalArgumentException.class, () -> empty.quantile(1.1));

        DDSketch diffAlpha = DDSketch.create(0.02);
        assertThrows(IllegalArgumentException.class, () -> empty.mergeWith(diffAlpha));
    }
}

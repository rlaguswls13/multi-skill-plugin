package com.msp.prob.kll;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class KllQuantileSketchTest {

    @Test
    void estimatesUniformQuantilesWithinTheoreticalRankError() {
        KllQuantileSketch sketch = KllQuantileSketch.create(200, 42L);
        int n = 50_000;
        for (int i = 1; i <= n; i++) {
            sketch.update(i);
        }

        assertEquals(n, sketch.count());
        assertEquals(1.0, sketch.min(), 1e-12);
        assertEquals((double) n, sketch.max(), 1e-12);
        assertTrue(sketch.retainedItems() < n / 20, "Sketch must compress stream significantly");

        double eps = sketch.normalizedRankError();
        double[] qs = {0.1, 0.25, 0.5, 0.75, 0.9, 0.99};
        double[] estimates = sketch.quantiles(qs);

        for (int i = 0; i < qs.length; i++) {
            double expected = qs[i] * n;
            assertEquals(expected, estimates[i], eps * n,
                    "Quantile q=" + qs[i] + " exceeded theoretical error bound");
        }
    }

    @Test
    void computesAccurateRankAndCdfOnSkewedStream() {
        KllQuantileSketch sketch = KllQuantileSketch.create(200, 99L);
        Random rng = new Random(777L);
        int n = 20_000;
        double[] raw = new double[n];
        for (int i = 0; i < n; i++) {
            // Exponential distribution (latency-like)
            double v = -Math.log(1.0 - rng.nextDouble()) * 50.0;
            raw[i] = v;
            sketch.update(v);
        }
        Arrays.sort(raw);

        double[] splits = {10.0, 50.0, 100.0, 200.0};
        double[] cdf = sketch.cdf(splits);
        for (int i = 0; i < splits.length; i++) {
            double split = splits[i];
            int countLe = 0;
            for (double v : raw) {
                if (v <= split) {
                    countLe++;
                }
            }
            double exactRank = (double) countLe / n;
            assertEquals(exactRank, cdf[i], 0.02);
            assertEquals(cdf[i], sketch.rank(split), 1e-12);
        }
    }

    @Test
    void mergeCombinesTwoIndependentSketchesAccurately() {
        KllQuantileSketch left = KllQuantileSketch.create(200, 11L);
        KllQuantileSketch right = KllQuantileSketch.create(200, 22L);

        for (int i = 1; i <= 10_000; i++) {
            left.update(i);
        }
        for (int i = 10_001; i <= 20_000; i++) {
            right.update(i);
        }

        KllQuantileSketch merged = KllQuantileSketch.combine(left, right, 33L);
        assertEquals(20_000L, merged.count());
        assertEquals(1.0, merged.min(), 1e-12);
        assertEquals(20_000.0, merged.max(), 1e-12);
        assertEquals(10_000.0, merged.quantile(0.5), 350.0);
        assertEquals(19_000.0, merged.quantile(0.95), 350.0);
    }

    @Test
    void deterministicSeedProducesBitIdenticalResults() {
        KllQuantileSketch a = KllQuantileSketch.create(64, 2026L);
        KllQuantileSketch b = KllQuantileSketch.create(64, 2026L);
        Random r1 = new Random(555L);
        Random r2 = new Random(555L);

        for (int i = 0; i < 5_000; i++) {
            a.update(r1.nextGaussian() * 100.0);
            b.update(r2.nextGaussian() * 100.0);
        }

        assertEquals(a.retainedItems(), b.retainedItems());
        assertArrayEquals(
                a.quantiles(0.1, 0.5, 0.9, 0.99),
                b.quantiles(0.1, 0.5, 0.9, 0.99),
                0.0);
    }

    @Test
    void handlesEmptySketchAndRejectsInvalidInputs() {
        KllQuantileSketch empty = KllQuantileSketch.create(64, 1L);
        assertTrue(empty.isEmpty());
        assertTrue(Double.isNaN(empty.quantile(0.5)));
        assertTrue(Double.isNaN(empty.rank(10.0)));
        assertTrue(Double.isNaN(empty.min()));
        assertTrue(Double.isNaN(empty.max()));

        assertThrows(IllegalArgumentException.class, () -> KllQuantileSketch.create(4));
        assertThrows(IllegalArgumentException.class, () -> empty.update(Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> empty.update(Double.POSITIVE_INFINITY));
        assertThrows(IllegalArgumentException.class, () -> empty.quantile(-0.01));
        assertThrows(IllegalArgumentException.class, () -> empty.quantile(1.01));
        assertThrows(IllegalArgumentException.class, () -> empty.cdf(10.0, 10.0));
    }
}

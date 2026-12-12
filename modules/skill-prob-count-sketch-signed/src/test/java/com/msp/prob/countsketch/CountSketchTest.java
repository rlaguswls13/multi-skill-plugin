package com.msp.prob.countsketch;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CountSketchTest {

    @Test
    void estimatesHeavyHitterFrequenciesAccurately() {
        CountSketch sketch = CountSketch.create(2048, 7, 42L);

        sketch.add("hot-key-1", 5_000);
        sketch.add("hot-key-2", 2_500);
        for (int i = 0; i < 1_000; i++) {
            sketch.add("tail-key-" + i, 1);
        }

        long est1 = sketch.estimate("hot-key-1");
        long est2 = sketch.estimate("hot-key-2");
        long estAbsent = sketch.estimate("never-seen");

        assertEquals(5_000L, est1, 50L);
        assertEquals(2_500L, est2, 50L);
        assertTrue(Math.abs(estAbsent) <= 25L, "Expected near-zero estimate for unseen key, got " + estAbsent);
    }

    @Test
    void supportsNegativeUpdatesAndDeletions() {
        CountSketch sketch = CountSketch.create(1024, 7, 100L);

        sketch.add("inventory:sku-1", 120);
        sketch.add("inventory:sku-1", -45);
        sketch.add("inventory:sku-2", -80);
        sketch.add("inventory:sku-3", 50);
        sketch.add("inventory:sku-3", -50);

        assertEquals(75L, sketch.estimate("inventory:sku-1"));
        assertEquals(-80L, sketch.estimate("inventory:sku-2"));
        assertEquals(0L, sketch.estimate("inventory:sku-3"));
        assertEquals(-5L, sketch.netDeltaSum());
        assertEquals(5L, sketch.updateCount());
    }

    @Test
    void linearMergeMatchesDirectCombinedSketch() {
        CountSketch shardA = CountSketch.create(512, 5, 777L);
        CountSketch shardB = CountSketch.create(512, 5, 777L);
        CountSketch direct = CountSketch.create(512, 5, 777L);

        for (int i = 0; i < 200; i++) {
            String key = "key-" + (i % 40);
            long deltaA = (i % 3 == 0) ? -2L : 5L;
            long deltaB = (i % 4 == 0) ? -1L : 3L;
            shardA.add(key, deltaA);
            shardB.add(key, deltaB);
            direct.add(key, deltaA);
            direct.add(key, deltaB);
        }

        CountSketch merged = shardA.merge(shardB);
        for (int i = 0; i < 40; i++) {
            String key = "key-" + i;
            assertEquals(direct.estimate(key), merged.estimate(key));
        }
        assertEquals(direct.netDeltaSum(), merged.netDeltaSum());
        assertEquals(direct.updateCount(), merged.updateCount());

        shardA.mergeInPlace(shardB);
        assertEquals(direct.estimate("key-0"), shardA.estimate("key-0"));
    }

    @Test
    void accuracyFactoryAndInnerProductEstimation() {
        CountSketch a = CountSketch.withAccuracy(0.05, 0.01, 2026L);
        CountSketch b = CountSketch.withAccuracy(0.05, 0.01, 2026L);

        assertTrue(a.width() >= 400);
        assertTrue(a.depth() >= 5 && (a.depth() & 1) == 1);

        // True inner product: 10*20 + 30*(-5) + 40*10 = 200 - 150 + 400 = 450
        a.add("x", 10);
        a.add("y", 30);
        a.add("z", 40);

        b.add("x", 20);
        b.add("y", -5);
        b.add("z", 10);

        long estimatedDot = a.innerProduct(b);
        assertEquals(450L, estimatedDot, 20L);
    }

    @Test
    void clearResetsStateAndEvenDepthMedianWorks() {
        CountSketch sketch = CountSketch.create(64, 4, 11L);
        sketch.add("alpha", 100);
        assertEquals(100L, sketch.estimate("alpha"));

        sketch.clear();
        assertEquals(0L, sketch.estimate("alpha"));
        assertEquals(0L, sketch.updateCount());
        assertEquals(0L, sketch.netDeltaSum());
    }

    @Test
    void rejectsInvalidParametersAndIncompatibleMerges() {
        assertThrows(IllegalArgumentException.class, () -> CountSketch.create(1, 5));
        assertThrows(IllegalArgumentException.class, () -> CountSketch.create(16, 0));
        assertThrows(IllegalArgumentException.class, () -> CountSketch.withAccuracy(0.0, 0.01));
        assertThrows(IllegalArgumentException.class, () -> CountSketch.withAccuracy(0.05, 1.0));

        CountSketch s1 = CountSketch.create(64, 5, 1L);
        CountSketch s2 = CountSketch.create(64, 5, 2L);
        CountSketch s3 = CountSketch.create(128, 5, 1L);

        assertThrows(IllegalArgumentException.class, () -> s1.merge(s2));
        assertThrows(IllegalArgumentException.class, () -> s1.merge(s3));
        assertThrows(IllegalArgumentException.class, () -> s1.innerProduct(s2));
        assertThrows(NullPointerException.class, () -> s1.add(null));
        assertThrows(NullPointerException.class, () -> s1.estimate(null));
    }
}

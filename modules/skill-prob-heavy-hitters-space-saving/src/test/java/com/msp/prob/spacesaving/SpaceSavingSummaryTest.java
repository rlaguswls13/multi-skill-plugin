package com.msp.prob.spacesaving;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class SpaceSavingSummaryTest {

    @Test
    void exactCountsWhenDistinctItemsFitWithinCapacity() {
        SpaceSavingSummary<String> summary = SpaceSavingSummary.create(5);
        summary.add("alpha", 10);
        summary.add("beta", 25);
        summary.add("gamma", 15);

        assertEquals(50L, summary.totalCount());
        assertEquals(3, summary.trackedSize());

        List<SpaceSavingEntry<String>> top = summary.topK(3);
        assertEquals("beta", top.get(0).item());
        assertEquals(25L, top.get(0).estimatedCount());
        assertEquals(0L, top.get(0).maxError());
        assertEquals(25L, top.get(0).guaranteedMinCount());
        assertEquals("gamma", top.get(1).item());
        assertEquals("alpha", top.get(2).item());
    }

    @Test
    void guaranteesHeavyHitterRecallAndErrorBoundsUnderEviction() {
        int capacity = 20;
        SpaceSavingSummary<String> summary = SpaceSavingSummary.create(capacity);
        Map<String, Long> exact = new LinkedHashMap<>();
        Random rng = new Random(2026L);

        int totalEvents = 10_000;
        for (int i = 0; i < totalEvents; i++) {
            double u = rng.nextDouble();
            String item;
            if (u < 0.25) {
                item = "hot-1";
            } else if (u < 0.45) {
                item = "hot-2";
            } else if (u < 0.55) {
                item = "hot-3";
            } else {
                item = "tail-" + rng.nextInt(500);
            }
            summary.add(item);
            exact.merge(item, 1L, Long::sum);
        }

        assertEquals(totalEvents, summary.totalCount());
        assertEquals(capacity, summary.trackedSize());

        long theoreticalMaxError = summary.maxErrorBound();
        for (String hot : List.of("hot-1", "hot-2", "hot-3")) {
            SpaceSavingEntry<String> est = summary.estimate(hot).orElseThrow();
            long trueCount = exact.get(hot);
            assertTrue(est.estimatedCount() >= trueCount, "Space-Saving estimate must be >= trueCount");
            assertTrue(est.guaranteedMinCount() <= trueCount, "Lower bound must be <= trueCount");
            assertTrue(est.maxError() <= theoreticalMaxError, "Error must be <= floor(N/k)");
        }

        List<SpaceSavingEntry<String>> frequent = summary.frequentItems(0.08);
        List<String> frequentItems = frequent.stream().map(SpaceSavingEntry::item).toList();
        assertTrue(frequentItems.containsAll(List.of("hot-1", "hot-2", "hot-3")));
    }

    @Test
    void mergePreservesBoundsAcrossDistributedShards() {
        SpaceSavingSummary<String> shardA = SpaceSavingSummary.create(5);
        SpaceSavingSummary<String> shardB = SpaceSavingSummary.create(5);

        shardA.add("k1", 100);
        shardA.add("k2", 40);
        shardA.add("k3", 20);
        shardA.add("a1", 5);
        shardA.add("a2", 4);
        shardA.add("a3", 3); // triggers eviction in shardA

        shardB.add("k1", 80);
        shardB.add("k2", 70);
        shardB.add("b1", 10);
        shardB.add("b2", 8);
        shardB.add("b3", 6);
        shardB.add("b4", 2); // triggers eviction in shardB

        SpaceSavingSummary<String> merged = shardA.merge(shardB);
        assertEquals(shardA.totalCount() + shardB.totalCount(), merged.totalCount());
        assertEquals(5, merged.trackedSize());

        SpaceSavingEntry<String> k1 = merged.estimate("k1").orElseThrow();
        SpaceSavingEntry<String> k2 = merged.estimate("k2").orElseThrow();
        assertTrue(k1.estimatedCount() >= 180L && k1.guaranteedMinCount() <= 180L);
        assertTrue(k2.estimatedCount() >= 110L && k2.guaranteedMinCount() <= 110L);
        assertEquals("k1", merged.topK(1).get(0).item());
    }

    @Test
    void handlesEmptySummaryAndZeroTopKGracefully() {
        SpaceSavingSummary<String> summary = SpaceSavingSummary.create(4);
        assertEquals(0L, summary.totalCount());
        assertEquals(0L, summary.minMonitoredCount());
        assertTrue(summary.topK().isEmpty());
        assertTrue(summary.topK(0).isEmpty());
        assertTrue(summary.frequentItems(0.5).isEmpty());
        assertTrue(summary.estimate("missing").isEmpty());
    }

    @Test
    void rejectsInvalidArgumentsAndMismatchedMerge() {
        assertThrows(IllegalArgumentException.class, () -> SpaceSavingSummary.create(0));
        SpaceSavingSummary<String> s1 = SpaceSavingSummary.create(3);
        SpaceSavingSummary<String> s2 = SpaceSavingSummary.create(4);

        assertThrows(NullPointerException.class, () -> s1.add(null));
        assertThrows(IllegalArgumentException.class, () -> s1.add("x", 0));
        assertThrows(IllegalArgumentException.class, () -> s1.add("x", -5));
        assertThrows(IllegalArgumentException.class, () -> s1.topK(-1));
        assertThrows(IllegalArgumentException.class, () -> s1.frequentItems(0.0));
        assertThrows(IllegalArgumentException.class, () -> s1.frequentItems(1.1));
        assertThrows(IllegalArgumentException.class, () -> s1.merge(s2));
    }
}

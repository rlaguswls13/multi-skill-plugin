package com.msp.prob.misragries;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class MisraGriesSummaryTest {

    @Test
    void detectsHeavyHittersInStreamAndRespectsErrorBound() {
        MisraGriesSummary<String> summary = new MisraGriesSummary<>(3);
        // Total N = 100, k = 3 -> error bound = 100 / 4 = 25
        for (int i = 0; i < 45; i++) summary.add("/api/orders");
        for (int i = 0; i < 30; i++) summary.add("/api/search");
        for (int i = 0; i < 25; i++) summary.add("/api/noise-" + i);

        List<HeavyHitter<String>> top = summary.topK();
        assertEquals(100L, summary.totalCount());
        assertEquals(25L, summary.maxErrorBound());
        assertFalse(top.isEmpty());
        assertEquals("/api/orders", top.get(0).item());
        assertEquals("/api/search", top.get(1).item());

        // Error bound guarantee: f - N/(k+1) <= estimate <= f
        assertTrue(summary.estimate("/api/orders") >= 45 - 25 && summary.estimate("/api/orders") <= 45);
        assertTrue(summary.estimate("/api/search") >= 30 - 25 && summary.estimate("/api/search") <= 30);
    }

    @Test
    void weightedAddMatchesRepeatedSingleAddsExactly() {
        MisraGriesSummary<String> weighted = new MisraGriesSummary<>(2);
        weighted.add("A", 5);
        weighted.add("B", 3);
        weighted.add("C", 4);

        MisraGriesSummary<String> single = new MisraGriesSummary<>(2);
        for (int i = 0; i < 5; i++) single.add("A");
        for (int i = 0; i < 3; i++) single.add("B");
        for (int i = 0; i < 4; i++) single.add("C");

        assertEquals(single.topK(), weighted.topK());
        assertEquals(List.of(new HeavyHitter<>("A", 2L), new HeavyHitter<>("C", 1L)), weighted.topK());
    }

    @Test
    void mergesDistributedSummariesPreservingErrorBound() {
        MisraGriesSummary<String> shard1 = new MisraGriesSummary<>(3);
        shard1.add("hot-key-1", 50);
        shard1.add("hot-key-2", 20);
        shard1.add("cold-a", 10);
        shard1.add("cold-b", 5);

        MisraGriesSummary<String> shard2 = new MisraGriesSummary<>(3);
        shard2.add("hot-key-1", 40);
        shard2.add("hot-key-2", 35);
        shard2.add("cold-c", 8);
        shard2.add("cold-d", 7);

        MisraGriesSummary<String> merged = MisraGriesSummary.combine(shard1, shard2);
        assertEquals(175L, merged.totalCount());
        assertTrue(merged.activeCounterCount() <= 3);

        List<HeavyHitter<String>> top2 = merged.topK(2);
        assertEquals(2, top2.size());
        assertEquals("hot-key-1", top2.get(0).item());
        assertEquals("hot-key-2", top2.get(1).item());

        long bound = merged.maxErrorBound(); // 175 / 4 = 43
        assertTrue(merged.estimate("hot-key-1") >= 90 - bound);
        assertTrue(merged.estimate("hot-key-2") >= 55 - bound);
    }

    @Test
    void supportsSelfMergeAndReset() {
        MisraGriesSummary<String> summary = new MisraGriesSummary<>(2);
        summary.add("alpha", 10);
        summary.add("beta", 6);
        summary.merge(summary);

        assertEquals(32L, summary.totalCount());
        assertEquals(20L, summary.estimate("alpha"));
        assertEquals(12L, summary.estimate("beta"));

        summary.reset();
        assertTrue(summary.isEmpty());
        assertEquals(0L, summary.totalCount());
        assertTrue(summary.topK().isEmpty());
    }

    @Test
    void rejectsInvalidArgumentsAndHandlesEdgeCases() {
        assertThrows(IllegalArgumentException.class, () -> new MisraGriesSummary<>(0));
        assertThrows(IllegalArgumentException.class, () -> new MisraGriesSummary<>(-5));

        MisraGriesSummary<String> summary = new MisraGriesSummary<>(2);
        assertThrows(NullPointerException.class, () -> summary.add(null));
        assertThrows(IllegalArgumentException.class, () -> summary.add("x", 0));
        assertThrows(IllegalArgumentException.class, () -> summary.add("x", -3));
        assertThrows(NullPointerException.class, () -> summary.merge(null));
        assertThrows(IllegalArgumentException.class, () -> summary.topK(-1));
        assertEquals(List.of(), summary.topK(0));
        assertEquals(0L, summary.estimate("absent"));
    }
}

package com.msp.prob.lossycounting;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

class LossyCountingTest {

    @Test
    void detectsAllFrequentItemsWithZeroFalseNegativesAndBoundedError() {
        double epsilon = 0.01;
        double support = 0.05;
        LossyCounting<String> lc = LossyCounting.create(epsilon, support);

        Map<String, Long> exact = new LinkedHashMap<>();
        Random rng = new Random(1337L);
        int n = 10_000;

        for (int i = 0; i < n; i++) {
            double u = rng.nextDouble();
            String item;
            if (u < 0.20) {
                item = "hot-A";
            } else if (u < 0.32) {
                item = "hot-B";
            } else if (u < 0.40) {
                item = "hot-C";
            } else {
                item = "noise-" + rng.nextInt(1_000);
            }
            lc.add(item);
            exact.merge(item, 1L, Long::sum);
        }

        assertEquals(n, lc.totalCount());
        assertEquals(100L, lc.bucketWidth());
        assertEquals(100L, lc.pruneCount());

        List<LossyEntry<String>> frequent = lc.frequentItems();
        Set<String> frequentKeys = frequent.stream().map(LossyEntry::item).collect(Collectors.toSet());

        // Zero false negatives: every item with true count >= s * N must be returned
        for (Map.Entry<String, Long> e : exact.entrySet()) {
            if (e.getValue() >= support * n) {
                assertTrue(frequentKeys.contains(e.getKey()), "Missing true frequent item: " + e.getKey());
            }
        }

        // Bounded false positives & accuracy guarantee
        for (LossyEntry<String> entry : frequent) {
            long trueFreq = exact.get(entry.item());
            assertTrue(trueFreq >= (support - epsilon) * n,
                    "Item below (s - epsilon)*N must not appear: " + entry.item());
            assertTrue(entry.estimatedCount() <= trueFreq, "estimatedCount must be <= trueCount");
            assertTrue(entry.upperBoundCount() >= trueFreq, "estimatedCount + maxError must be >= trueCount");
            assertTrue(trueFreq - entry.estimatedCount() <= epsilon * n);
        }
    }

    @Test
    void periodicBucketPruningRemovesOneShotNoiseItems() {
        LossyCounting<String> lc = LossyCounting.create(0.05, 0.20); // bucketWidth = 20
        // Insert 200 completely unique items -> 10 bucket boundaries -> all pruned!
        for (int i = 0; i < 200; i++) {
            lc.add("unique-" + i);
        }

        assertEquals(200L, lc.totalCount());
        assertEquals(10L, lc.pruneCount());
        assertEquals(0, lc.trackedSize());
        assertTrue(lc.frequentItems().isEmpty());
    }

    @Test
    void batchWeightedAddMatchesSingleItemSemanticsAcrossBucketBoundaries() {
        LossyCounting<String> single = LossyCounting.create(0.1, 0.3); // width = 10
        LossyCounting<String> batched = LossyCounting.create(0.1, 0.3);

        for (int i = 0; i < 25; i++) {
            single.add("A");
        }
        batched.add("A", 25);

        for (int i = 0; i < 15; i++) {
            single.add("B");
        }
        batched.add("B", 15);

        assertEquals(single.totalCount(), batched.totalCount());
        assertEquals(single.currentBucket(), batched.currentBucket());
        assertEquals(single.pruneCount(), batched.pruneCount());
        assertEquals(single.frequentItems(), batched.frequentItems());
        assertEquals(single.estimate("A"), batched.estimate("A"));
        assertEquals(single.estimate("B"), batched.estimate("B"));
    }

    @Test
    void supportsCustomThresholdQueriesAndEmptyState() {
        LossyCounting<String> lc = LossyCounting.create(0.02, 0.10);
        assertTrue(lc.frequentItems().isEmpty());
        assertTrue(lc.allTracked().isEmpty());
        assertTrue(lc.estimate("x").isEmpty());

        lc.add("major", 60);
        lc.add("medium", 25);
        lc.add("minor", 15);

        assertEquals(1, lc.frequentItems(0.50).size());
        assertEquals("major", lc.frequentItems(0.50).get(0).item());
        assertEquals(2, lc.frequentItems(0.25).size());
    }

    @Test
    void rejectsInvalidParametersAndInputs() {
        assertThrows(IllegalArgumentException.class, () -> LossyCounting.create(0.0, 0.5));
        assertThrows(IllegalArgumentException.class, () -> LossyCounting.create(1.0, 0.5));
        assertThrows(IllegalArgumentException.class, () -> LossyCounting.create(0.2, 0.2));
        assertThrows(IllegalArgumentException.class, () -> LossyCounting.create(0.2, 0.1));
        assertThrows(IllegalArgumentException.class, () -> LossyCounting.create(0.1, 1.1));

        LossyCounting<String> lc = LossyCounting.create(0.05, 0.2);
        assertThrows(NullPointerException.class, () -> lc.add(null));
        assertThrows(IllegalArgumentException.class, () -> lc.add("a", 0));
        assertThrows(IllegalArgumentException.class, () -> lc.add("a", -3));
        assertThrows(IllegalArgumentException.class, () -> lc.frequentItems(0.05));
    }
}

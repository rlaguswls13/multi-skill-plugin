package com.msp.time.intervaltree;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class IntervalTreeTest {

    @Test
    void rangeAndPointOverlapQueriesWithHalfOpenSemantics() {
        IntervalTree<String> tree = new IntervalTree<>();
        tree.insert(10, 20, "A");
        tree.insert(15, 25, "B");
        tree.insert(20, 30, "C");
        tree.insert(35, 40, "D");

        // [12, 20) overlaps A and B, NOT C (half-open boundary at 20)
        List<String> overlaps = tree.queryOverlaps(12, 20).stream().map(TimeInterval::payload).toList();
        assertEquals(List.of("A", "B"), overlaps);

        // Point query at 20 hits B and C, NOT A
        List<String> at20 = tree.queryPoint(20).stream().map(TimeInterval::payload).toList();
        assertEquals(List.of("B", "C"), at20);

        assertTrue(tree.hasOverlap(38, 50));
        assertFalse(tree.hasOverlap(30, 35));
    }

    @Test
    void findsAllOverlappingPairsAndMaxConcurrency() {
        IntervalTree<String> tree = new IntervalTree<>();
        tree.insert(0, 10, "M1");
        tree.insert(5, 15, "M2");
        tree.insert(8, 12, "M3");
        tree.insert(20, 30, "M4");

        List<IntervalOverlapPair<String>> pairs = tree.findAllOverlappingPairs();
        assertEquals(3, pairs.size());
        assertEquals(3, tree.maxConcurrency());
    }

    @Test
    void handlesInstantIntervalsAndDuplicateBoundsWithDistinctPayloads() {
        IntervalTree<String> tree = new IntervalTree<>();
        Instant t1 = Instant.parse("2026-06-01T09:00:00Z");
        Instant t2 = Instant.parse("2026-06-01T10:00:00Z");
        tree.insert(t1, t2, "Room-A");
        tree.insert(t1, t2, "Room-B");

        List<TimeInterval<String>> found = tree.queryPoint(Instant.parse("2026-06-01T09:30:00Z"));
        assertEquals(2, found.size());
        assertEquals(List.of("Room-A", "Room-B"), found.stream().map(TimeInterval::payload).toList());
    }

    @Test
    void scalesToFiftyThousandIntervalsWithFastLogNQueries() {
        IntervalTree<Integer> tree = new IntervalTree<>();
        int count = 50_000;
        for (int i = 0; i < count; i++) {
            long start = i * 10L;
            tree.insert(start, start + 15L, i);
        }
        assertEquals(count, tree.size());

        // Query near middle: [250_000, 250_020)
        // Intervals with start < 250_020 and end > 250_000:
        // i=24999 -> [249990, 250005), i=25000 -> [250000, 250015), i=25001 -> [250010, 250025)
        List<Integer> hits = tree.queryOverlaps(250_000L, 250_020L).stream().map(TimeInterval::payload).toList();
        assertEquals(List.of(24999, 25000, 25001), hits);
    }

    @Test
    void rejectsInvertedIntervalsAndQueries() {
        IntervalTree<String> tree = new IntervalTree<>();
        assertThrows(IllegalArgumentException.class, () -> tree.insert(20, 10, "bad"));
        assertThrows(IllegalArgumentException.class, () -> tree.queryOverlaps(30, 20));
        assertThrows(IllegalArgumentException.class, () -> tree.hasOverlap(30, 20));
    }
}

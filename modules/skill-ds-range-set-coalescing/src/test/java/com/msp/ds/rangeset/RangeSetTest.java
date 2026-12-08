package com.msp.ds.rangeset;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class RangeSetTest {

    @Test
    void testContinuousCoalescingAndLookup() {
        RangeSet<Double> set = new RangeSet<>();
        set.add(1.0, 3.0);
        set.add(5.0, 8.0);
        set.add(3.0, 5.0); // bridges [1.0, 3.0] and [5.0, 8.0]

        assertEquals(1, set.size());
        assertEquals(List.of(Range.closed(1.0, 8.0)), set.asRanges());
        assertTrue(set.contains(1.0));
        assertTrue(set.contains(4.5));
        assertTrue(set.contains(8.0));
        assertFalse(set.contains(0.99));
        assertFalse(set.contains(8.01));
        assertTrue(set.encloses(2.0, 7.5));
        assertFalse(set.encloses(0.5, 5.0));
    }

    @Test
    void testContinuousRemoveSplitsIntoOpenBoundariesAndReCoalesces() {
        RangeSet<Double> set = new RangeSet<>();
        set.add(0.0, 10.0);
        set.remove(3.0, 7.0);

        assertEquals(2, set.size());
        assertEquals(List.of(Range.closedOpen(0.0, 3.0), Range.openClosed(7.0, 10.0)), set.asRanges());
        assertTrue(set.contains(2.999));
        assertFalse(set.contains(3.0));
        assertFalse(set.contains(5.0));
        assertFalse(set.contains(7.0));
        assertTrue(set.contains(7.001));

        // Re-adding [3.0, 7.0] coalesces cleanly back into [0.0, 10.0]
        set.add(3.0, 7.0);
        assertEquals(List.of(Range.closed(0.0, 10.0)), set.asRanges());
    }

    @Test
    void testDiscreteIntegerCoalescingAndSplitting() {
        RangeSet<Integer> ports = RangeSet.forIntegers();
        ports.add(8000, 8010);
        ports.add(8011, 8020); // adjacent discrete integers coalesce!
        assertEquals(List.of(Range.closed(8000, 8020)), ports.asRanges());

        ports.remove(8005, 8015);
        assertEquals(List.of(Range.closed(8000, 8004), Range.closed(8016, 8020)), ports.asRanges());
        assertTrue(ports.contains(8004));
        assertFalse(ports.contains(8005));
        assertFalse(ports.contains(8015));
        assertTrue(ports.contains(8016));
        assertEquals(Optional.of(Range.closed(8000, 8004)), ports.rangeContaining(8002));
        assertEquals(Optional.of(Range.closed(8000, 8020)), ports.span());
    }

    @Test
    void testRemoveAcrossMultipleRanges() {
        RangeSet<Long> set = RangeSet.forLongs();
        set.add(1L, 5L);
        set.add(10L, 15L);
        set.add(20L, 25L);

        set.remove(3L, 22L);
        assertEquals(List.of(Range.closed(1L, 2L), Range.closed(23L, 25L)), set.asRanges());
        assertTrue(set.encloses(1L, 2L));
        assertFalse(set.encloses(1L, 3L));
    }

    @Test
    void testEmptyClearAndInvalidArguments() {
        RangeSet<Integer> set = RangeSet.forIntegers();
        assertTrue(set.isEmpty());
        assertEquals(Optional.empty(), set.span());

        set.add(1, 10);
        set.clear();
        assertTrue(set.isEmpty());

        assertThrows(IllegalArgumentException.class, () -> Range.closed(10, 5));
        assertThrows(IllegalArgumentException.class, () -> Range.open(5, 5));
        assertThrows(IllegalArgumentException.class, () -> Range.closedOpen(5, 5));
        assertThrows(NullPointerException.class, () -> set.add(null));
        assertThrows(NullPointerException.class, () -> set.contains(null));
    }
}

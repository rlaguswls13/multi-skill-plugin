package com.msp.ds.rangemap;

import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class NonOverlappingRangeMapTest {

    @Test
    void splitsOverlappingRangeAndCoalescesAdjacentEqualValues() {
        var rm = new NonOverlappingRangeMap<String>();
        rm.put(0, 100, "BASIC");
        rm.put(30, 60, "PRO");

        assertEquals(3, rm.entries().size());
        assertEquals(Optional.of("BASIC"), rm.get(10));
        assertEquals(Optional.of("PRO"), rm.get(45));
        assertEquals(Optional.of("BASIC"), rm.get(80));

        // Coalesce back to single range
        rm.put(30, 60, "BASIC");
        assertEquals(1, rm.entries().size());
        assertEquals(0, rm.entries().get(0).startInclusive());
        assertEquals(100, rm.entries().get(0).endExclusive());
    }

    @Test
    void removesSubRangeLeavingCleanGap() {
        var rm = new NonOverlappingRangeMap<Integer>();
        rm.put(10, 50, 1);
        rm.remove(20, 30);
        assertEquals(2, rm.entries().size());
        assertEquals(Optional.empty(), rm.get(25));
        assertEquals(Optional.of(1), rm.get(30));
    }

    @Test
    void rejectsInvalidBounds() {
        var rm = new NonOverlappingRangeMap<String>();
        assertThrows(IllegalArgumentException.class, () -> rm.put(10, 10, "x"));
        assertThrows(IllegalArgumentException.class, () -> rm.put(20, 10, "x"));
    }
}

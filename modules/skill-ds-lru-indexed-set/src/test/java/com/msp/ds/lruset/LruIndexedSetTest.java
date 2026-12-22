package com.msp.ds.lruset;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class LruIndexedSetTest {

    @Test
    void promotesTouchedElementsAndEvictsLeastRecentlyUsed() {
        var set = new LruIndexedSet<String>(3);
        assertEquals(Optional.empty(), set.add("a"));
        assertEquals(Optional.empty(), set.add("b"));
        assertEquals(Optional.empty(), set.add("c"));
        assertTrue(set.touch("a")); // order: b, c, a

        assertEquals(Optional.of("b"), set.add("d"));
        assertFalse(set.contains("b"));
        assertEquals(List.of("d", "a", "c"), set.toListMostRecentFirst());
    }

    @Test
    void reAddingExistingElementPromotesWithoutEviction() {
        var set = new LruIndexedSet<Integer>(2);
        set.add(1);
        set.add(2);
        assertEquals(Optional.empty(), set.add(1));
        assertEquals(List.of(1, 2), set.toListMostRecentFirst());
        assertTrue(set.remove(2));
        assertEquals(1, set.size());
    }

    @Test
    void rejectsNonPositiveCapacityOrNullElement() {
        assertThrows(IllegalArgumentException.class, () -> new LruIndexedSet<>(0));
        assertThrows(NullPointerException.class, () -> new LruIndexedSet<String>(2).add(null));
    }
}

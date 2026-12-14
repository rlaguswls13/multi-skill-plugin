package com.msp.ds.skiplist;

import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class OrderedSkipListTest {

    @Test
    void insertsLooksUpRemovesAndScansSortedRanges() {
        var sl = new OrderedSkipList<Integer, String>(new Random(42L));
        for (int i = 20; i >= 1; i--) sl.put(i, "v" + i);
        assertEquals(20, sl.size());
        assertEquals(Optional.of("v10"), sl.get(10));
        assertTrue(sl.remove(10));
        assertEquals(Optional.empty(), sl.get(10));
        assertEquals(19, sl.size());

        var r = sl.range(8, 12);
        assertEquals(4, r.size()); // 8, 9, 11, 12
    }

    @Test
    void updatesValueForDuplicateKey() {
        var sl = new OrderedSkipList<String, Integer>(new Random(1L));
        sl.put("a", 1);
        sl.put("a", 2);
        assertEquals(1, sl.size());
        assertEquals(Optional.of(2), sl.get("a"));
    }

    @Test
    void returnsFalseRemovingMissingKey() {
        var sl = new OrderedSkipList<String, Integer>(new Random(1L));
        assertFalse(sl.remove("nope"));
    }
}

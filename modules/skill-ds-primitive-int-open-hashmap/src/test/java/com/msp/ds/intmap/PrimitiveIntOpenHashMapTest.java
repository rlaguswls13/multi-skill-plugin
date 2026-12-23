package com.msp.ds.intmap;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PrimitiveIntOpenHashMapTest {

    @Test
    void putsGetsUpdatesAndHandlesZeroAndNegativeKeys() {
        PrimitiveIntOpenHashMap map = new PrimitiveIntOpenHashMap();
        map.put(0, 100);
        map.put(-42, 200);
        map.put(0, 101);
        assertEquals(2, map.size());
        assertEquals(101, map.getOrDefault(0, -1));
        assertEquals(200, map.getOrDefault(-42, -1));
        assertEquals(-1, map.getOrDefault(99, -1));
    }

    @Test
    void resizesAndPreservesAllEntries() {
        PrimitiveIntOpenHashMap map = new PrimitiveIntOpenHashMap(16);
        for (int i = 0; i < 500; i++) {
            map.put(i * 7, i * 13);
        }
        assertEquals(500, map.size());
        for (int i = 0; i < 500; i++) {
            assertEquals(i * 13, map.getOrDefault(i * 7, -1));
        }
    }

    @Test
    void supportsDeletionAndReinsertionWithTombstones() {
        PrimitiveIntOpenHashMap map = new PrimitiveIntOpenHashMap();
        map.put(10, 1);
        map.put(20, 2);
        assertTrue(map.remove(10));
        assertFalse(map.containsKey(10));
        assertEquals(1, map.size());
        map.put(10, 99);
        assertEquals(99, map.getOrDefault(10, -1));
    }
}

package com.msp.ds.multimap;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class IndexedMultiMapTest {

    @Test
    void setMultiMapDeduplicatesValuesPerKey() {
        var mm = IndexedMultiMap.<String, String>setMultiMap();
        assertTrue(mm.put("tag", "java"));
        assertFalse(mm.put("tag", "java"));
        assertTrue(mm.put("tag", "spring"));
        assertEquals(2, mm.totalValueCount());
        assertEquals(1, mm.keyCount());
    }

    @Test
    void listMultiMapRetainsDuplicatesAndCleansEmptyBuckets() {
        var mm = IndexedMultiMap.<String, Integer>listMultiMap();
        mm.putAll("nums", List.of(1, 1, 2));
        assertEquals(3, mm.totalValueCount());
        assertTrue(mm.removeValue("nums", 1));
        assertEquals(2, mm.get("nums").size());
        mm.removeAll("nums");
        assertEquals(0, mm.keyCount());
        assertEquals(0, mm.totalValueCount());
    }

    @Test
    void returnsEmptyCollectionForMissingKey() {
        var mm = IndexedMultiMap.<String, String>listMultiMap();
        assertTrue(mm.get("absent").isEmpty());
    }
}

package com.msp.ds.bimap;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class BidirectionalBiMapTest {

    @Test
    void supportsForwardAndReverseLookupsAndRejectsDuplicateValues() {
        var bm = new BidirectionalBiMap<String, Integer>();
        bm.put("KR", 82);
        bm.put("US", 1);

        assertEquals(82, bm.get("KR"));
        assertEquals("KR", bm.getKey(82));
        assertThrows(IllegalArgumentException.class, () -> bm.put("KOR", 82));
    }

    @Test
    void forcePutRebindsExistingValueToNewKey() {
        var bm = new BidirectionalBiMap<String, Integer>();
        bm.put("old", 10);
        bm.forcePut("new", 10);
        assertNull(bm.get("old"));
        assertEquals("new", bm.getKey(10));
        assertEquals(1, bm.size());
    }

    @Test
    void removesCleanlyFromBothDirections() {
        var bm = new BidirectionalBiMap<String, String>();
        bm.put("a", "1");
        bm.put("b", "2");
        assertEquals("1", bm.removeByKey("a"));
        assertNull(bm.getKey("1"));
        assertEquals("b", bm.removeByValue("2"));
        assertEquals(0, bm.size());
    }
}

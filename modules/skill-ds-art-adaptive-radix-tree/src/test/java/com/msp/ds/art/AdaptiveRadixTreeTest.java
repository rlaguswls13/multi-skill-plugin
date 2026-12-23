package com.msp.ds.art;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class AdaptiveRadixTreeTest {

    @Test
    void insertsSplitsEdgesAndRetrievesExactKeys() {
        AdaptiveRadixTree<Integer> art = new AdaptiveRadixTree<>();
        art.put("romane", 1);
        art.put("romanus", 2);
        art.put("romulus", 3);
        art.put("roman", 4);

        assertEquals(4, art.size());
        assertEquals(1, art.get("romane"));
        assertEquals(2, art.get("romanus"));
        assertEquals(3, art.get("romulus"));
        assertEquals(4, art.get("roman"));
        assertNull(art.get("roma"));
    }

    @Test
    void performsLexicographicalPrefixSearch() {
        AdaptiveRadixTree<String> art = new AdaptiveRadixTree<>();
        art.put("api/v1/users", "U1");
        art.put("api/v1/orders", "O1");
        art.put("api/v2/users", "U2");

        Map<String, String> v1 = art.prefixSearch("api/v1/");
        assertEquals(2, v1.size());
        assertEquals("O1", v1.get("api/v1/orders"));
        assertEquals("U1", v1.get("api/v1/users"));
    }

    @Test
    void overwritesExistingKeyWithoutIncreasingSize() {
        AdaptiveRadixTree<String> art = new AdaptiveRadixTree<>();
        assertNull(art.put("key", "v1"));
        assertEquals("v1", art.put("key", "v2"));
        assertEquals("v2", art.get("key"));
        assertEquals(1, art.size());
    }
}

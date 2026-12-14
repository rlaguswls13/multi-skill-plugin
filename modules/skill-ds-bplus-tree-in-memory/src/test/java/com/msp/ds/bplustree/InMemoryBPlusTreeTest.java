package com.msp.ds.bplustree;

import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class InMemoryBPlusTreeTest {

    @Test
    void insertsAcrossMultipleSplitsAndExecutesRangeScan() {
        var tree = new InMemoryBPlusTree<Integer, String>(4);
        for (int i = 1; i <= 50; i++) {
            tree.put(i, "v" + i);
        }
        assertEquals(50, tree.size());
        assertEquals(Optional.of("v25"), tree.get(25));
        assertEquals(Optional.empty(), tree.get(99));

        var range = tree.rangeQuery(10, 15);
        assertEquals(6, range.size());
        assertEquals(Map.entry(10, "v10"), range.get(0));
        assertEquals(Map.entry(15, "v15"), range.get(5));
    }

    @Test
    void updatesExistingKeyInPlace() {
        var tree = new InMemoryBPlusTree<String, Integer>(3);
        tree.put("a", 1);
        tree.put("a", 99);
        assertEquals(1, tree.size());
        assertEquals(Optional.of(99), tree.get("a"));
    }

    @Test
    void rejectsOrderBelowThree() {
        assertThrows(IllegalArgumentException.class, () -> new InMemoryBPlusTree<>(2));
    }
}

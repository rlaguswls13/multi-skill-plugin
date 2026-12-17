package com.msp.ds.indexedpq;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class IndexedPriorityQueueTest {

    @Test
    void supportsDynamicDecreaseAndIncreaseKey() {
        var pq = new IndexedPriorityQueue<String, Integer>();
        pq.put("jobA", 50);
        pq.put("jobB", 20);
        pq.put("jobC", 30);

        pq.put("jobA", 5); // decreaseKey
        assertEquals("jobA", pq.peekMin().orElseThrow().key());

        pq.put("jobA", 100); // increaseKey
        assertEquals("jobB", pq.pollMin().orElseThrow().key());
        assertEquals("jobC", pq.pollMin().orElseThrow().key());
        assertEquals("jobA", pq.pollMin().orElseThrow().key());
    }

    @Test
    void supportsArbitraryKeyRemoval() {
        var pq = new IndexedPriorityQueue<String, Double>();
        pq.put("a", 1.0);
        pq.put("b", 2.0);
        pq.put("c", 3.0);
        assertTrue(pq.remove("b"));
        assertFalse(pq.contains("b"));
        assertEquals(2, pq.size());
        assertEquals("a", pq.pollMin().orElseThrow().key());
        assertEquals("c", pq.pollMin().orElseThrow().key());
    }

    @Test
    void handlesEmptyQueue() {
        var pq = new IndexedPriorityQueue<String, Integer>();
        assertTrue(pq.isEmpty());
        assertTrue(pq.pollMin().isEmpty());
    }
}

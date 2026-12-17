package com.msp.ds.pairingheap;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class PairingHeapTest {

    @Test
    void extractsElementsInSortedOrder() {
        var heap = new PairingHeap<Integer>();
        for (int v : new int[]{42, 7, 19, 3, 99, 12}) heap.insert(v);
        List<Integer> sorted = new ArrayList<>();
        while (!heap.isEmpty()) sorted.add(heap.extractMin().orElseThrow());
        assertEquals(List.of(3, 7, 12, 19, 42, 99), sorted);
    }

    @Test
    void meldsTwoHeapsInO1() {
        var h1 = new PairingHeap<Integer>();
        var h2 = new PairingHeap<Integer>();
        h1.insert(10); h1.insert(30);
        h2.insert(5); h2.insert(20);

        h1.mergeWith(h2);
        assertEquals(4, h1.size());
        assertTrue(h2.isEmpty());
        assertEquals(Optional.of(5), h1.extractMin());
        assertEquals(Optional.of(10), h1.extractMin());
    }

    @Test
    void returnsEmptyOnEmptyHeap() {
        var h = new PairingHeap<String>();
        assertEquals(Optional.empty(), h.peekMin());
        assertEquals(Optional.empty(), h.extractMin());
    }
}

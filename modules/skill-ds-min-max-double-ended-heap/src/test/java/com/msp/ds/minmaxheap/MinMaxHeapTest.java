package com.msp.ds.minmaxheap;

import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class MinMaxHeapTest {

    @Test
    void pollsMinAndMaxCorrectly() {
        var h = new MinMaxHeap<Integer>();
        for (int v : new int[]{15, 3, 42, 7, 99, 1, 28, 64}) h.offer(v);
        assertEquals(Optional.of(1), h.peekMin());
        assertEquals(Optional.of(99), h.peekMax());

        assertEquals(Optional.of(1), h.pollMin());
        assertEquals(Optional.of(99), h.pollMax());
        assertEquals(Optional.of(3), h.pollMin());
        assertEquals(Optional.of(64), h.pollMax());
        assertEquals(4, h.size());
    }

    @Test
    void drainsAllElementsFromMaxEndInDescendingOrder() {
        var h = new MinMaxHeap<Integer>();
        for (int i = 1; i <= 20; i++) h.offer((i * 7) % 20);
        int prev = Integer.MAX_VALUE;
        while (!h.isEmpty()) {
            int cur = h.pollMax().orElseThrow();
            assertTrue(cur <= prev);
            prev = cur;
        }
    }

    @Test
    void handlesEmptyHeap() {
        var h = new MinMaxHeap<Integer>();
        assertTrue(h.peekMin().isEmpty());
        assertTrue(h.pollMax().isEmpty());
    }
}

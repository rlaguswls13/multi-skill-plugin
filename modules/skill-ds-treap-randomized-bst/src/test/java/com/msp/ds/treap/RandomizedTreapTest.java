package com.msp.ds.treap;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class RandomizedTreapTest {

    @Test
    void maintainsSortedOrderAndSupportsKthSmallest() {
        var treap = new RandomizedTreap<Integer>(new Random(42L));
        for (int v : List.of(50, 20, 70, 10, 30, 60, 80)) assertTrue(treap.insert(v));
        assertFalse(treap.insert(30));
        assertEquals(List.of(10, 20, 30, 50, 60, 70, 80), treap.inOrder());
        assertEquals(10, treap.kthSmallest(0));
        assertEquals(50, treap.kthSmallest(3));
        assertEquals(80, treap.kthSmallest(6));
    }

    @Test
    void deletesElementsPreservingBstAndSize() {
        var treap = new RandomizedTreap<Integer>(new Random(7L));
        for (int i = 1; i <= 10; i++) treap.insert(i);
        assertTrue(treap.delete(5));
        assertFalse(treap.contains(5));
        assertEquals(9, treap.size());
        assertEquals(6, treap.kthSmallest(4));
    }

    @Test
    void throwsOnOutOfBoundsKthSmallest() {
        var treap = new RandomizedTreap<Integer>(new Random(1L));
        assertThrows(IndexOutOfBoundsException.class, () -> treap.kthSmallest(0));
    }
}

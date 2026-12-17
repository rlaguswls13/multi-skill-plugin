package com.msp.ds.avltree;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AvlRankedTreeTest {

    @Test
    void maintainsLogarithmicHeightOnSortedInsertions() {
        var tree = new AvlRankedTree<Integer>();
        for (int i = 1; i <= 100; i++) tree.insert(i);
        assertEquals(100, tree.size());
        assertTrue(tree.height() <= 8);
        assertTrue(tree.contains(42));
    }

    @Test
    void computesExactRankAndKthSmallest() {
        var tree = new AvlRankedTree<Integer>();
        for (int v : new int[]{50, 20, 70, 10, 30}) tree.insert(v);
        assertEquals(10, tree.select(0));
        assertEquals(30, tree.select(2));
        assertEquals(70, tree.select(4));
        assertEquals(2, tree.rank(30));
        assertEquals(3, tree.rank(45));
    }

    @Test
    void rejectsOutOfBoundsSelect() {
        var tree = new AvlRankedTree<Integer>();
        assertThrows(IndexOutOfBoundsException.class, () -> tree.select(0));
    }
}

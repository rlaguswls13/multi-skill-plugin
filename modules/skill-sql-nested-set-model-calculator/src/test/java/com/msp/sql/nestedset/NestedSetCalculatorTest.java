package com.msp.sql.nestedset;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class NestedSetCalculatorTest {

    @Test
    void computesPreorderLeftRightAndDescendantCounts() {
        var tree = new NestedSetCalculator.TreeNode("root", List.of(
                new NestedSetCalculator.TreeNode("a", List.of(
                        NestedSetCalculator.TreeNode.leaf("a1"),
                        NestedSetCalculator.TreeNode.leaf("a2")
                )),
                NestedSetCalculator.TreeNode.leaf("b")
        ));

        var map = NestedSetCalculator.compute(tree);
        assertEquals(1, map.get("root").lft());
        assertEquals(10, map.get("root").rgt());
        assertEquals(4, map.get("root").descendantCount());
        assertEquals(2, map.get("a").descendantCount());
        assertTrue(map.get("b").isLeaf());
        assertTrue(NestedSetCalculator.isValid(List.copyOf(map.values())));
    }

    @Test
    void queriesSubtreeByRange() {
        var tree = new NestedSetCalculator.TreeNode("root", List.of(
                new NestedSetCalculator.TreeNode("a", List.of(NestedSetCalculator.TreeNode.leaf("a1"))),
                NestedSetCalculator.TreeNode.leaf("b")
        ));
        var map = NestedSetCalculator.compute(tree);
        var sub = NestedSetCalculator.subtreeOf(map, "a");
        assertEquals(1, sub.size());
        assertEquals("a1", sub.get(0).id());
    }

    @Test
    void detectsCorruptedNestedSetBounds() {
        assertFalse(NestedSetCalculator.isValid(List.of(
                new NestedSetCalculator.NestedSetEntry("x", 1, 3, 0)
        )));
    }
}

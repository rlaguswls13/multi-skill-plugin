package com.msp.ds.timsort;

import org.junit.jupiter.api.Test;

import java.util.Comparator;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class RunOptimizedTimSorterTest {

    record Item(int key, int seq) {}

    @Test
    void preservesStabilityForEqualKeys() {
        Item[] items = {new Item(2, 1), new Item(1, 1), new Item(2, 2), new Item(1, 2), new Item(2, 3)};
        RunOptimizedTimSorter.sort(items, Comparator.comparingInt(Item::key));
        assertEquals(1, items[0].seq());
        assertEquals(2, items[1].seq());
        assertEquals(1, items[2].seq());
        assertEquals(2, items[3].seq());
        assertEquals(3, items[4].seq());
    }

    @Test
    void sortsPartiallySortedAndDescendingRuns() {
        Integer[] arr = new Integer[100];
        for (int i = 0; i < 50; i++) arr[i] = 50 - i;
        for (int i = 50; i < 100; i++) arr[i] = i;
        RunOptimizedTimSorter.sort(arr, Comparator.naturalOrder());
        for (int i = 1; i < arr.length; i++) {
            assertTrue(arr[i - 1] <= arr[i]);
        }
    }

    @Test
    void sortedCopyReturnsNewSortedList() {
        List<String> out = RunOptimizedTimSorter.sortedCopy(List.of("c", "a", "b"), Comparator.naturalOrder());
        assertEquals(List.of("a", "b", "c"), out);
    }
}

package com.msp.ds.unionfind;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.NoSuchElementException;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class DisjointSetTest {

    @Test
    void testUnionFindAndConnectedComponents() {
        DisjointSet<String> dsu = new DisjointSet<>(List.of("A", "B", "C", "D", "E"));
        assertEquals(5, dsu.size());
        assertEquals(5, dsu.componentCount());
        assertFalse(dsu.connected("A", "B"));

        assertTrue(dsu.union("A", "B"));
        assertTrue(dsu.union("B", "C"));
        assertFalse(dsu.union("A", "C")); // already connected

        assertTrue(dsu.connected("A", "C"));
        assertEquals(dsu.find("A"), dsu.find("C"));
        assertEquals(3, dsu.componentSize("A"));
        assertEquals(3, dsu.componentSize("C"));
        assertEquals(1, dsu.componentSize("D"));
        assertEquals(3, dsu.componentCount());

        assertTrue(dsu.union("D", "E"));
        assertEquals(2, dsu.componentCount());
        assertEquals(2, dsu.componentSize("E"));
    }

    @Test
    void testAutoRegistrationOnUnionAndMakeSetIdempotency() {
        DisjointSet<Integer> dsu = new DisjointSet<>();
        assertTrue(dsu.makeSet(10));
        assertFalse(dsu.makeSet(10));
        assertEquals(1, dsu.size());

        assertTrue(dsu.union(10, 20));
        assertTrue(dsu.union(30, 40));
        assertEquals(4, dsu.size());
        assertEquals(2, dsu.componentCount());
        assertTrue(dsu.connected(10, 20));
        assertFalse(dsu.connected(10, 30));
    }

    @Test
    void testComponentsGrouping() {
        DisjointSet<String> dsu = new DisjointSet<>(List.of("svc-1", "svc-2", "svc-3", "svc-4"));
        dsu.union("svc-1", "svc-2");
        dsu.union("svc-3", "svc-4");

        List<Set<String>> groups = dsu.components();
        assertEquals(2, groups.size());
        assertTrue(groups.contains(Set.of("svc-1", "svc-2")));
        assertTrue(groups.contains(Set.of("svc-3", "svc-4")));
    }

    @Test
    void testLargeChainStressAndPathCompression() {
        int n = 50_000;
        DisjointSet<Integer> dsu = new DisjointSet<>(n);
        for (int i = 0; i < n; i++) {
            dsu.makeSet(i);
        }
        for (int i = 0; i < n - 1; i++) {
            dsu.union(i, i + 1);
        }
        assertEquals(1, dsu.componentCount());
        assertEquals(n, dsu.componentSize(0));
        assertTrue(dsu.connected(0, n - 1));
        assertEquals(dsu.find(0), dsu.find(n - 1));
    }

    @Test
    void testAbsentElementsAndInvalidArguments() {
        DisjointSet<String> dsu = new DisjointSet<>();
        assertFalse(dsu.contains("ghost"));
        assertFalse(dsu.connected("ghost", "ghost"));
        assertEquals(0, dsu.componentSize("ghost"));
        assertThrows(NoSuchElementException.class, () -> dsu.find("ghost"));

        assertThrows(IllegalArgumentException.class, () -> new DisjointSet<>(-1));
        assertThrows(NullPointerException.class, () -> dsu.makeSet(null));
        assertThrows(NullPointerException.class, () -> dsu.union(null, "a"));
        assertThrows(NullPointerException.class, () -> dsu.find(null));
    }
}

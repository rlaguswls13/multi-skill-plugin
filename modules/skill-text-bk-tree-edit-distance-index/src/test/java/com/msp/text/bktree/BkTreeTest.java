package com.msp.text.bktree;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class BkTreeTest {

    @Test
    void computesAccurateLevenshteinDistances() {
        assertEquals(0, LevenshteinDistance.compute("kitten", "kitten"));
        assertEquals(3, LevenshteinDistance.compute("kitten", "sitting"));
        assertEquals(5, LevenshteinDistance.compute("", "hello"));
        assertEquals(1, LevenshteinDistance.compute("한글", "한국"));
        assertEquals(2, LevenshteinDistance.compute("book", "back"));
    }

    @Test
    void indexesDictionaryAndReturnsSortedFuzzyMatches() {
        BkTree tree = new BkTree();
        int inserted = tree.addAll(List.of("book", "books", "cake", "boo", "boon", "cook", "cart", "cape"));
        assertEquals(8, inserted);
        assertEquals(8, tree.size());
        assertFalse(tree.add("book")); // duplicate ignored

        List<BkTreeMatch> matches = tree.search("boox", 1);
        assertEquals(List.of(
                new BkTreeMatch("boo", 1),
                new BkTreeMatch("book", 1),
                new BkTreeMatch("boon", 1)
        ), matches);

        List<BkTreeMatch> broader = tree.search("book", 1);
        assertEquals(new BkTreeMatch("book", 0), broader.get(0));
        assertTrue(broader.contains(new BkTreeMatch("boo", 1)));
        assertTrue(broader.contains(new BkTreeMatch("boon", 1)));
        assertTrue(broader.contains(new BkTreeMatch("books", 1)));
        assertTrue(broader.contains(new BkTreeMatch("cook", 1)));
    }

    @Test
    void supportsCaseInsensitiveLookupAndPreservesOriginalTerm() {
        BkTree tree = new BkTree(false);
        tree.addAll(List.of("Kubernetes", "Kafka", "Kotlin"));
        assertFalse(tree.add("kubernetes"));
        assertTrue(tree.contains("KUBERNETES"));

        Optional<BkTreeMatch> closest = tree.findClosest("kubernetis", 1);
        assertTrue(closest.isPresent());
        assertEquals("Kubernetes", closest.get().term());
        assertEquals(1, closest.get().distance());
    }

    @Test
    void handlesEmptyTreeAndZeroMaxDistance() {
        BkTree tree = new BkTree();
        assertTrue(tree.isEmpty());
        assertTrue(tree.search("test", 2).isEmpty());
        assertTrue(tree.findClosest("test", 2).isEmpty());
        assertFalse(tree.contains("test"));

        tree.addAll(List.of("alpha", "alps", "beta"));
        assertEquals(List.of(new BkTreeMatch("alpha", 0)), tree.search("alpha", 0));
        assertTrue(tree.search("alph", 0).isEmpty());
    }

    @Test
    void rejectsNullInputsAndNegativeMaxDistance() {
        BkTree tree = new BkTree();
        assertThrows(IllegalArgumentException.class, () -> tree.add(null));
        assertThrows(IllegalArgumentException.class, () -> tree.addAll(null));
        assertThrows(IllegalArgumentException.class, () -> tree.search(null, 1));
        assertThrows(IllegalArgumentException.class, () -> tree.search("abc", -1));
        assertThrows(IllegalArgumentException.class, () -> LevenshteinDistance.compute(null, "a"));
    }
}

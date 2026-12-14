package com.msp.text.dawg;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DawgMinimalAutomatonTest {

    @Test
    void compressesSharedSuffixesIntoMinimalStates() {
        List<String> words = List.of("walking", "talking", "baking", "making", "walked", "talked", "baked");
        var dawg = DawgMinimalAutomaton.fromWords(words);
        for (String w : words) assertTrue(dawg.contains(w));
        assertFalse(dawg.contains("walk"));
        assertFalse(dawg.contains("maked"));
        assertEquals(7, dawg.wordCount());
        // Shared "-ing" and "-ed" suffixes dramatically reduce state count below total chars (~44)
        assertTrue(dawg.stateCount() < 25, "Expected compressed states < 25, got " + dawg.stateCount());
    }

    @Test
    void handlesEmptyLexiconAndDuplicates() {
        var empty = DawgMinimalAutomaton.fromWords(List.of());
        assertFalse(empty.contains("a"));
        assertEquals(0, empty.wordCount());

        var dup = DawgMinimalAutomaton.fromWords(List.of("cat", "cat", "cats"));
        assertEquals(2, dup.wordCount());
        assertTrue(dup.contains("cats"));
    }

    @Test
    void handlesNullQueryGracefully() {
        var dawg = DawgMinimalAutomaton.fromWords(List.of("hello"));
        assertFalse(dawg.contains(null));
    }
}

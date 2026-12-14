package com.msp.text.symspell;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SymSpellCorrectorTest {

    @Test
    void correctsInsertionDeletionSubstitutionAndTransposition() {
        var sym = new SymSpellCorrector(2);
        sym.addWord("kubernetes", 500);
        sym.addWord("algorithm", 300);

        assertEquals("kubernetes", sym.lookup("kubernets", 1).get(0).term());
        assertEquals("kubernetes", sym.lookup("kuberentes", 1).get(0).term());
        assertEquals("algorithm", sym.lookup("algoritm", 1).get(0).term());
    }

    @Test
    void ranksByEditDistanceFirstThenFrequency() {
        var sym = new SymSpellCorrector(2);
        sym.addWord("cat", 10);
        sym.addWord("car", 100);
        sym.addWord("card", 500);

        List<SymSpellCorrector.Suggestion> res = sym.lookup("caz", 3);
        assertEquals("car", res.get(0).term()); // dist 1, freq 100
        assertEquals("cat", res.get(1).term()); // dist 1, freq 10
        assertEquals("card", res.get(2).term()); // dist 2, freq 500
    }

    @Test
    void returnsExactMatchWithDistanceZero() {
        var sym = new SymSpellCorrector(2);
        sym.addWord("java", 1000);
        var res = sym.lookup("JAVA", 1);
        assertEquals(0, res.get(0).editDistance());
        assertEquals("java", res.get(0).term());
    }

    @Test
    void returnsEmptyWhenBeyondMaxEditDistance() {
        var sym = new SymSpellCorrector(1);
        sym.addWord("elephant", 100);
        assertTrue(sym.lookup("elphnt", 5).isEmpty());
    }

    @Test
    void rejectsInvalidMaxEditDistance() {
        assertThrows(IllegalArgumentException.class, () -> new SymSpellCorrector(0));
        assertThrows(IllegalArgumentException.class, () -> new SymSpellCorrector(4));
    }
}

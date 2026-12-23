package com.msp.prob.bm25stats;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class Bm25CorpusStatsTest {

    @Test
    void tracksDfAvgdlAndRareTermHasHigherIdf() {
        var stats = new Bm25CorpusStats();
        stats.addDocument(List.of("java", "java", "spring"));
        stats.addDocument(List.of("java", "kotlin"));
        stats.addDocument(List.of("java", "rust", "wasm", "simd"));

        assertEquals(3, stats.documentCount());
        assertEquals(3.0, stats.averageDocumentLength(), 1e-9);
        assertEquals(3, stats.documentFrequency("java"));
        assertEquals(1, stats.documentFrequency("rust"));
        assertTrue(stats.idf("rust") > stats.idf("java"));
    }

    @Test
    void computesPositiveBm25Score() {
        var stats = new Bm25CorpusStats();
        stats.addDocument(List.of("search", "engine"));
        stats.addDocument(List.of("database", "index"));
        double score = stats.bm25TermScore("search", 2, 2, 1.2, 0.75);
        assertTrue(score > 0.0);
        assertEquals(0.0, stats.bm25TermScore("search", 0, 2, 1.2, 0.75));
    }

    @Test
    void handlesEmptyCorpus() {
        var stats = new Bm25CorpusStats();
        assertEquals(0.0, stats.averageDocumentLength());
        assertEquals(0, stats.documentFrequency("missing"));
    }
}

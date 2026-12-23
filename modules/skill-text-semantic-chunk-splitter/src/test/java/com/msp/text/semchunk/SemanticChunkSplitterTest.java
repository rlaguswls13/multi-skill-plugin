package com.msp.text.semchunk;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SemanticChunkSplitterTest {

    @Test
    void splitsByParagraphBoundariesWithOverlap() {
        String doc = "First paragraph here.\n\nSecond paragraph here.\n\nThird paragraph here.";
        var chunks = SemanticChunkSplitter.split(doc, 35, 8);
        assertTrue(chunks.size() >= 2);
        assertEquals(0, chunks.get(0).index());
    }

    @Test
    void fallsBackToHardSplitForOversizedSingleToken() {
        String huge = "x".repeat(100);
        var chunks = SemanticChunkSplitter.split(huge, 40, 0);
        assertEquals(3, chunks.size());
        assertEquals(40, chunks.get(0).charLength());
    }

    @Test
    void rejectsInvalidOverlap() {
        assertThrows(IllegalArgumentException.class, () -> SemanticChunkSplitter.split("abc", 10, 10));
    }
}

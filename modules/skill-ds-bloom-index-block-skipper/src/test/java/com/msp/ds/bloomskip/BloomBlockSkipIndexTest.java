package com.msp.ds.bloomskip;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BloomBlockSkipIndexTest {

    @Test
    void alwaysIncludesMatchingBlockAndSkipsDisjointBlocks() {
        var idx = new BloomBlockSkipIndex(512, 4)
                .indexBlock("b1", List.of("user:1", "user:2"))
                .indexBlock("b2", List.of("user:100", "user:200"));
        assertTrue(idx.candidateBlocks("user:1").contains("b1"));
        assertFalse(idx.candidateBlocks("user:1").contains("b2"));
    }

    @Test
    void returnsEmptyForMissingKeyAcrossBlocks() {
        var idx = new BloomBlockSkipIndex(1024, 4)
                .indexBlock("b1", List.of("alpha", "beta"));
        assertEquals(List.of(), idx.candidateBlocks("totally-absent-key-99999"));
    }

    @Test
    void rejectsInvalidParameters() {
        assertThrows(IllegalArgumentException.class, () -> new BloomBlockSkipIndex(4, 2));
    }
}

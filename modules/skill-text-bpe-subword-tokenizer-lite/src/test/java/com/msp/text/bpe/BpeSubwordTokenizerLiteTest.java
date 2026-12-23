package com.msp.text.bpe;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class BpeSubwordTokenizerLiteTest {

    @Test
    void learnsFrequentSubwordMergesAndRoundTrips() {
        var bpe = BpeSubwordTokenizerLite.train(List.of("low low low lower lower newest newest widest"), 8);
        assertFalse(bpe.merges().isEmpty());
        List<String> tokens = bpe.tokenize("low lower");
        assertTrue(tokens.size() < 8);
        assertEquals("low lower", bpe.decode(tokens));
    }

    @Test
    void encodesTokensToVocabularyIds() {
        var bpe = BpeSubwordTokenizerLite.train(List.of("aa bb aa bb"), 4);
        List<Integer> ids = bpe.encode("aa bb");
        assertFalse(ids.isEmpty());
        assertTrue(ids.stream().allMatch(id -> id >= 0));
    }

    @Test
    void rejectsEmptyCorpus() {
        assertThrows(IllegalArgumentException.class, () -> BpeSubwordTokenizerLite.train(List.of(), 5));
    }
}

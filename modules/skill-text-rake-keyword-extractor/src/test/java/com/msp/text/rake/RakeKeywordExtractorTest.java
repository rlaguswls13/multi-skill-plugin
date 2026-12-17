package com.msp.text.rake;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RakeKeywordExtractorTest {

    @Test
    void ranksMultiWordTechnicalPhrasesHighest() {
        String text = "Compatibility of systems of linear constraints over the set of natural numbers. "
                + "Criteria of compatibility of a system of linear Diophantine equations, strict inequations.";
        var extractor = new RakeKeywordExtractor();
        var keywords = extractor.extract(text, 3);

        assertEquals(3, keywords.size());
        assertTrue(keywords.get(0).score() >= keywords.get(1).score());
        assertTrue(keywords.stream().anyMatch(k -> k.phrase().contains("linear diophantine equations")));
    }

    @Test
    void returnsEmptyListForBlankInput() {
        assertTrue(new RakeKeywordExtractor().extract("   ", 5).isEmpty());
    }

    @Test
    void rejectsNonPositiveTopK() {
        assertThrows(IllegalArgumentException.class, () -> new RakeKeywordExtractor().extract("hello", 0));
    }
}

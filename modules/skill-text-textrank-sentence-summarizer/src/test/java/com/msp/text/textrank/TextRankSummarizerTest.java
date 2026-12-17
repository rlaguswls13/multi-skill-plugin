package com.msp.text.textrank;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class TextRankSummarizerTest {

    @Test
    void selectsCentralSentencesPreservingDocumentOrder() {
        List<String> sentences = List.of(
                "Java modules enable clean modular architecture.",
                "Clean modular architecture improves maintainability and Java build speed.",
                "Bananas grow in tropical climates.",
                "Java build speed and modular architecture benefit large teams."
        );
        var summary = TextRankSummarizer.summarize(sentences, 2);
        assertEquals(2, summary.size());
        assertTrue(summary.get(0).index() < summary.get(1).index());
        assertFalse(summary.stream().anyMatch(s -> s.text().contains("Bananas")));
    }

    @Test
    void handlesEmptyInput() {
        assertTrue(TextRankSummarizer.summarize(List.of(), 3).isEmpty());
    }

    @Test
    void rejectsNonPositiveTopK() {
        assertThrows(IllegalArgumentException.class, () -> TextRankSummarizer.summarize(List.of("a"), 0));
    }
}

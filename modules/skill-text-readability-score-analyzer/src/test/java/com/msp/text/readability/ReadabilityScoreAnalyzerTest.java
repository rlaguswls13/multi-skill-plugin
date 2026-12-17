package com.msp.text.readability;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ReadabilityScoreAnalyzerTest {

    @Test
    void scoresSimpleProseHigherReadingEaseThanAcademicProse() {
        var simple = ReadabilityScoreAnalyzer.analyze("The cat sat on the mat. The dog ran fast. It was fun.");
        var complex = ReadabilityScoreAnalyzer.analyze(
                "Interdisciplinary algorithmic implementations necessitate comprehensive architectural orchestration.");

        assertTrue(simple.fleschReadingEase() > complex.fleschReadingEase());
        assertTrue(complex.fleschKincaidGrade() > simple.fleschKincaidGrade());
    }

    @Test
    void countsSyllablesReasonably() {
        assertEquals(1, ReadabilityScoreAnalyzer.countSyllables("cat"));
        assertEquals(3, ReadabilityScoreAnalyzer.countSyllables("computer"));
    }

    @Test
    void rejectsBlankText() {
        assertThrows(IllegalArgumentException.class, () -> ReadabilityScoreAnalyzer.analyze("  "));
    }
}

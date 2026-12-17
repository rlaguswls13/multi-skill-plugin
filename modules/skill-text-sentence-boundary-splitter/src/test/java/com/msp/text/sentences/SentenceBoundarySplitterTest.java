package com.msp.text.sentences;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SentenceBoundarySplitterTest {

    @Test
    void splitsNormalSentencesAndPreservesAbbreviationsAndDecimals() {
        String text = "Dr. Smith released v2.5 today. Is it fast? Yes! Visit e.g. docs for details.";
        List<String> out = SentenceBoundarySplitter.split(text);
        assertEquals(List.of(
                "Dr. Smith released v2.5 today.",
                "Is it fast?",
                "Yes!",
                "Visit e.g. docs for details."
        ), out);
    }

    @Test
    void handlesEllipsisAndTrailingFragment() {
        List<String> out = SentenceBoundarySplitter.split("Wait... what happened? Still loading");
        assertEquals(List.of("Wait...", "what happened?", "Still loading"), out);
    }

    @Test
    void returnsEmptyForBlankText() {
        assertTrue(SentenceBoundarySplitter.split("   ").isEmpty());
        assertTrue(SentenceBoundarySplitter.split(null).isEmpty());
    }
}

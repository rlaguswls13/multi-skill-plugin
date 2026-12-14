package com.msp.text.stemmer;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PorterStemmerEnglishTest {

    @Test
    void stemsPluralsAndVerbSuffixes() {
        assertEquals("caress", PorterStemmerEnglish.stem("caresses"));
        assertEquals("poni", PorterStemmerEnglish.stem("ponies"));
        assertEquals("cat", PorterStemmerEnglish.stem("cats"));
        assertEquals("run", PorterStemmerEnglish.stem("running"));
        assertEquals("hop", PorterStemmerEnglish.stem("hopping"));
    }

    @Test
    void stemsDerivationalSuffixes() {
        assertEquals("relat", PorterStemmerEnglish.stem("relational"));
        assertEquals("happi", PorterStemmerEnglish.stem("happiness"));
        assertEquals("hope", PorterStemmerEnglish.stem("hopeful"));
    }

    @Test
    void leavesShortWordsIntact() {
        assertEquals("go", PorterStemmerEnglish.stem("GO"));
        assertEquals("a", PorterStemmerEnglish.stem("a"));
    }
}

package com.msp.text.numwords;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class HumanNumberWordParserTest {

    @Test
    void parsesEnglishNumberWords() {
        assertEquals(2345L, HumanNumberWordParser.parseEnglish("two thousand three hundred and forty-five"));
        assertEquals(1_005_000L, HumanNumberWordParser.parseEnglish("one million five thousand"));
        assertEquals(-42L, HumanNumberWordParser.parseEnglish("minus forty two"));
    }

    @Test
    void parsesKoreanNumberWords() {
        assertEquals(3520L, HumanNumberWordParser.parseKorean("삼천오백이십"));
        assertEquals(120_000_000L, HumanNumberWordParser.parseKorean("일억 이천만"));
        assertEquals(10_000L, HumanNumberWordParser.parseKorean("만"));
    }

    @Test
    void rejectsUnknownTokens() {
        assertThrows(IllegalArgumentException.class, () -> HumanNumberWordParser.parseEnglish("two eleventy"));
        assertThrows(IllegalArgumentException.class, () -> HumanNumberWordParser.parseKorean("삼천원"));
    }
}

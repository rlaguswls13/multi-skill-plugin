package com.msp.time.fuzzydate;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class FuzzyDateParserMultiTest {

    @Test
    void parsesIsoDottedSlashedAndKoreanDates() {
        LocalDate expected = LocalDate.of(2026, 11, 19);
        assertEquals(expected, FuzzyDateParserMulti.parse("2026-11-19"));
        assertEquals(expected, FuzzyDateParserMulti.parse("2026.11.19"));
        assertEquals(expected, FuzzyDateParserMulti.parse("2026/11/19"));
        assertEquals(expected, FuzzyDateParserMulti.parse("2026년 11월 19일"));
    }

    @Test
    void parsesEnglishOrdinalAndMonthNameFormats() {
        LocalDate expected = LocalDate.of(2026, 11, 19);
        assertEquals(expected, FuzzyDateParserMulti.parse("Nov 19th, 2026"));
        assertEquals(expected, FuzzyDateParserMulti.parse("19 Nov 2026"));
    }

    @Test
    void returnsEmptyOrThrowsOnUnparseableInput() {
        assertTrue(FuzzyDateParserMulti.tryParse("not-a-date").isEmpty());
        assertThrows(IllegalArgumentException.class, () -> FuzzyDateParserMulti.parse("invalid"));
    }
}

package com.msp.text.stopword;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class MultilangStopwordFilterTest {

    @Test
    void filtersEnglishAndKoreanStopwords() {
        var filter = MultilangStopwordFilter.defaultEnKo(List.of());
        assertEquals(List.of("java", "backend", "engine"),
                filter.tokenizeAndFilter("The Java and Backend is an Engine!"));
        assertEquals(List.of("자바", "플러그인", "검색"),
                filter.tokenizeAndFilter("이 자바 및 플러그인 검색"));
    }

    @Test
    void supportsCustomExtraStopwords() {
        var filter = MultilangStopwordFilter.defaultEnKo(List.of("internal"));
        assertTrue(filter.isStopword("INTERNAL"));
        assertEquals(List.of("api"), filter.filterTokens(List.of("Internal", "API")));
    }

    @Test
    void handlesBlankTextGracefully() {
        var filter = MultilangStopwordFilter.defaultEnKo(List.of());
        assertTrue(filter.tokenizeAndFilter("   ").isEmpty());
    }
}

package com.msp.text.zalgo;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ZAlgorithmSearchTest {

    @Test
    void computesExactZArray() {
        assertArrayEquals(new int[]{0, 1, 0, 2, 1, 0}, ZAlgorithmSearch.computeZArray("aabaaX"));
    }

    @Test
    void findsOverlappingPatternOccurrences() {
        assertEquals(List.of(0, 2, 4), ZAlgorithmSearch.findAll("abababa", "aba"));
        assertEquals(3, ZAlgorithmSearch.countOccurrences("abababa", "aba"));
    }

    @Test
    void supportsUnicodeAndKoreanPatterns() {
        assertEquals(List.of(0, 4), ZAlgorithmSearch.findAll("가나다라가나다", "가나다"));
    }

    @Test
    void returnsEmptyWhenNotFoundOrPatternTooLong() {
        assertEquals(List.of(), ZAlgorithmSearch.findAll("abcdef", "xyz"));
        assertEquals(List.of(), ZAlgorithmSearch.findAll("ab", "abcd"));
        assertEquals(List.of(), ZAlgorithmSearch.findAll("abc", ""));
    }

    @Test
    void handlesEmptyZArray() {
        assertArrayEquals(new int[0], ZAlgorithmSearch.computeZArray(""));
    }
}

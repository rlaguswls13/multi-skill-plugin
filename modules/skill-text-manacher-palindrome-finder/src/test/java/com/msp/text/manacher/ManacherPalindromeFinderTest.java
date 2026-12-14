package com.msp.text.manacher;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ManacherPalindromeFinderTest {

    @Test
    void findsOddLengthLongestPalindrome() {
        var span = ManacherPalindromeFinder.longestPalindrome("xyzracecar123");
        assertEquals("racecar", span.text());
        assertEquals(3, span.startIndex());
        assertEquals(10, span.endExclusive());
    }

    @Test
    void findsEvenLengthLongestPalindrome() {
        var span = ManacherPalindromeFinder.longestPalindrome("abccba");
        assertEquals("abccba", span.text());
        assertTrue(ManacherPalindromeFinder.isPalindrome("abccba"));
    }

    @Test
    void countsAllPalindromicSubstringsInLinearTime() {
        assertEquals(6L, ManacherPalindromeFinder.countPalindromicSubstrings("aaa"));
        assertEquals(3L, ManacherPalindromeFinder.countPalindromicSubstrings("abc"));
    }

    @Test
    void supportsKoreanPalindromes() {
        var span = ManacherPalindromeFinder.longestPalindrome("안녕기러기반가워");
        assertEquals("기러기", span.text());
    }

    @Test
    void handlesEmptyAndSingleCharInputs() {
        assertEquals("", ManacherPalindromeFinder.longestPalindrome("").text());
        assertEquals(0L, ManacherPalindromeFinder.countPalindromicSubstrings(""));
        assertTrue(ManacherPalindromeFinder.isPalindrome("a"));
    }
}

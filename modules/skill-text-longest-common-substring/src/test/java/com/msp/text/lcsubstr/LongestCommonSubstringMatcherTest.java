package com.msp.text.lcsubstr;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class LongestCommonSubstringMatcherTest {

    @Test
    void findsExactLongestCommonContiguousSubstring() {
        var res = LongestCommonSubstringMatcher.find("OldSite:LinuxGuide", "NewSite:LinuxHandbook");
        assertEquals("Site:Linux", res.substring());
        assertEquals(10, res.length());
        assertEquals(3, res.startInA());
        assertEquals(3, res.startInB());
    }

    @Test
    void handlesDisjointStrings() {
        var res = LongestCommonSubstringMatcher.find("abc", "xyz");
        assertEquals(0, res.length());
        assertEquals("", res.substring());
    }

    @Test
    void computesNormalizedSimilarityRatio() {
        assertEquals(1.0, LongestCommonSubstringMatcher.similarityRatio("same", "same"), 1e-9);
        assertEquals(0.0, LongestCommonSubstringMatcher.similarityRatio("abc", "def"), 1e-9);
    }
}

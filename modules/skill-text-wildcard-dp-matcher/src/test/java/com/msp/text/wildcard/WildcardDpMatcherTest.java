package com.msp.text.wildcard;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class WildcardDpMatcherTest {

    @Test
    void matchesStarAndQuestionWildcards() {
        assertTrue(WildcardDpMatcher.matches("report-2026-12.csv", "report-????-*.csv"));
        assertTrue(WildcardDpMatcher.matches("abc", "***"));
        assertFalse(WildcardDpMatcher.matches("report-26.csv", "report-????-*.csv"));
    }

    @Test
    void supportsCaseInsensitiveMatching() {
        assertFalse(WildcardDpMatcher.matches("App.JAR", "*.jar", true));
        assertTrue(WildcardDpMatcher.matches("App.JAR", "*.jar", false));
    }

    @Test
    void handlesPathologicalStarPatternsWithoutBacktrackingExplosion() {
        String longText = "a".repeat(200) + "b";
        String evilPattern = "*a*a*a*a*a*a*a*a*a*a*c";
        assertFalse(WildcardDpMatcher.matches(longText, evilPattern));
    }

    @Test
    void filtersCandidateLists() {
        List<String> res = WildcardDpMatcher.filter(
                List.of("a.java", "b.kt", "c.java", "d.txt"), "*.java", true);
        assertEquals(List.of("a.java", "c.java"), res);
    }

    @Test
    void handlesEmptyStringsAndPatterns() {
        assertTrue(WildcardDpMatcher.matches("", ""));
        assertTrue(WildcardDpMatcher.matches("", "***"));
        assertFalse(WildcardDpMatcher.matches("", "?"));
    }
}

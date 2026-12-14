package com.msp.dsl.regexnfa;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ThompsonRegexEngineTest {

    @Test
    void matchesAlternationGroupingAndQuantifiers() {
        var re = ThompsonRegexEngine.compile("(ab|cd)+e?.");
        assertTrue(re.matches("abex"));
        assertTrue(re.matches("cdabz"));
        assertFalse(re.matches("ae"));
        assertFalse(re.matches("ab"));
    }

    @Test
    void handlesPathologicalRedosPatternInLinearTime() {
        // Classic catastrophic backtracking pattern a?^25 a^25 against 25 'a's
        StringBuilder pat = new StringBuilder();
        for (int i = 0; i < 25; i++) pat.append("a?");
        for (int i = 0; i < 25; i++) pat.append("a");
        var re = ThompsonRegexEngine.compile(pat.toString());
        assertTrue(re.matches("a".repeat(25)));
        assertFalse(re.matches("a".repeat(24)));
    }

    @Test
    void rejectsMalformedPatterns() {
        assertThrows(IllegalArgumentException.class, () -> ThompsonRegexEngine.compile("(abc"));
        assertThrows(IllegalArgumentException.class, () -> ThompsonRegexEngine.compile("*abc"));
    }
}

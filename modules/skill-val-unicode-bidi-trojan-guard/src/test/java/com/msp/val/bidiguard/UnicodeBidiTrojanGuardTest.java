package com.msp.val.bidiguard;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class UnicodeBidiTrojanGuardTest {

    @Test
    void detectsTrojanSourceRloAndLriCharacters() {
        String malicious = "if (accessLevel != \"user\u202E \u2066// admin\u2069\")";
        var res = UnicodeBidiTrojanGuard.scan(malicious);
        assertFalse(res.safe());
        assertEquals(3, res.findings().size());
        assertEquals("U+202E", res.findings().get(0).unicodeHex());
    }

    @Test
    void stripsBidiControlCharactersCleanly() {
        String cleaned = UnicodeBidiTrojanGuard.stripBidiControls("hello\u202Eworld\u2066!");
        assertEquals("helloworld!", cleaned);
    }

    @Test
    void passesNormalMultilingualText() {
        assertTrue(UnicodeBidiTrojanGuard.scan("안녕하세요 Hello 123").safe());
    }
}

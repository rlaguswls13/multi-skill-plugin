package com.msp.text.confusable;

import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class UnicodeConfusableGuardTest {

    @Test
    void detectsCyrillicHomoglyphSpoofingInLatinDomains() {
        // 'p' + Cyrillic 'а' (U+0430) + "ypal.com"
        String spoofed = "p\u0430ypal.com";
        assertTrue(UnicodeConfusableGuard.areConfusable("paypal.com", spoofed));
        assertEquals("paypal.com", UnicodeConfusableGuard.toSkeleton(spoofed));
        assertFalse(UnicodeConfusableGuard.isSafeLatinIdentifier(spoofed));

        ConfusableAnalysis analysis = UnicodeConfusableGuard.analyze(spoofed);
        assertTrue(analysis.mixedScript());
        assertTrue(analysis.hasConfusableChars());
        assertTrue(analysis.isSuspicious());
        assertEquals(Set.of(Character.UnicodeScript.LATIN, Character.UnicodeScript.CYRILLIC), analysis.scripts());
        assertEquals(1, analysis.findings().size());
        assertEquals(1, analysis.findings().get(0).index());
        assertEquals("a", analysis.findings().get(0).mappedTo());
    }

    @Test
    void detectsGreekLookalikesAndMixedScripts() {
        // Greek Omicron 'ο' (U+03BF) and Alpha 'α' (U+03B1) in "admin" / "google"
        String spoofed = "g\u03BF\u03BFgle";
        assertTrue(UnicodeConfusableGuard.areConfusable("google", spoofed));
        assertTrue(UnicodeConfusableGuard.isMixedScript(spoofed));
        assertTrue(UnicodeConfusableGuard.analyze(spoofed).isSuspicious());
    }

    @Test
    void normalizesNfkcCompatibilityFormsAndInvisibleZeroWidthChars() {
        // Full-width "Ａｄｍｉｎ" + zero-width space
        String input = "\uFF21\uFF44\u200B\uFF4D\uFF49\uFF4E";
        assertEquals("Admin", UnicodeConfusableGuard.toSkeleton(input));
        assertTrue(UnicodeConfusableGuard.areConfusable("Admin", input));
        assertTrue(UnicodeConfusableGuard.areConfusableIgnoreCase("admin", input));
        assertFalse(UnicodeConfusableGuard.isSafeLatinIdentifier(input)); // zero-width char present
    }

    @Test
    void acceptsCleanLatinIdentifiersAndRecognizesKoreanLatinMixing() {
        assertTrue(UnicodeConfusableGuard.isSafeLatinIdentifier("service_api_v2"));
        ConfusableAnalysis clean = UnicodeConfusableGuard.analyze("service_api_v2");
        assertFalse(clean.mixedScript());
        assertFalse(clean.hasConfusableChars());
        assertFalse(clean.isSuspicious());

        ConfusableAnalysis koreanLatin = UnicodeConfusableGuard.analyze("한글API");
        assertTrue(koreanLatin.mixedScript());
        assertFalse(koreanLatin.hasConfusableChars());
        assertFalse(koreanLatin.isSuspicious()); // Hangul+Latin without homoglyphs is not suspicious spoofing
    }

    @Test
    void handlesEmptyStringsAndRejectsNullInputs() {
        assertEquals("", UnicodeConfusableGuard.normalizeNfkc(""));
        assertEquals("", UnicodeConfusableGuard.toSkeleton(""));
        assertFalse(UnicodeConfusableGuard.isSafeLatinIdentifier(""));
        assertFalse(UnicodeConfusableGuard.isMixedScript("12345-_."));

        assertThrows(NullPointerException.class, () -> UnicodeConfusableGuard.normalizeNfkc(null));
        assertThrows(NullPointerException.class, () -> UnicodeConfusableGuard.toSkeleton(null));
        assertThrows(NullPointerException.class, () -> UnicodeConfusableGuard.analyze(null));
        assertThrows(NullPointerException.class, () -> UnicodeConfusableGuard.areConfusable(null, "a"));
    }
}

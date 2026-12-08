package com.msp.romanizer;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class KoreanRomanizerTest {

    @Test
    @DisplayName("Romanize Korean words accurately according to standard rules")
    void testRomanize() {
        // 안 = ㅇ(null) + ㅏ(a) + ㄴ(n) = an
        // 녕 = ㄴ(n) + ㅕ(yeo) + ㅇ(ng) = nyeong
        // 하 = ㅎ(h) + ㅏ(a) = ha
        // 세 = ㅅ(s) + ㅔ(e) = se
        // 요 = ㅇ(null) + ㅛ(yo) = yo
        assertEquals("annyeonghaseyo", KoreanRomanizer.romanize("안녕하세요"));

        // 한국어
        // 한 = h + a + n = han
        // 국 = g + u + k = guk
        // 어 = eo = eo
        assertEquals("hangukeo", KoreanRomanizer.romanize("한국어"));

        // 혼합 문자
        assertEquals("Hello world seoul", KoreanRomanizer.romanize("Hello world 서울"));
    }

    @Test
    @DisplayName("Generate URL-safe slug from mixed Korean and English title")
    void testToSlug() {
        String title = "스프링 부트 3.0 & 카프카 실전 가이드!";
        String slug = KoreanRomanizer.toSlug(title);

        assertFalse(slug.contains(" "));
        assertFalse(slug.contains("!"));
        assertFalse(slug.contains("&"));
        assertTrue(slug.contains("3-0"));
        assertTrue(slug.startsWith("seupeuring-buteu-3-0"));
    }

    @Test
    @DisplayName("Return empty string for null, empty, blank, or symbol-only inputs")
    void testNullEmptyAndSymbolInputs() {
        assertEquals("", KoreanRomanizer.romanize(null));
        assertEquals("", KoreanRomanizer.romanize(""));
        assertEquals("", KoreanRomanizer.toSlug(null));
        assertEquals("", KoreanRomanizer.toSlug(""));
        assertEquals("", KoreanRomanizer.toSlug("   \t\n  "));
        assertEquals("", KoreanRomanizer.toSlug("!!!@@@###"));
    }

    @Test
    @DisplayName("Handle Hangul Unicode boundary syllables, double consonants, and complex finals")
    void testHangulUnicodeBoundaries() {
        // First Hangul syllable U+AC00 (가) and last Hangul syllable U+D7A3 (힣)
        assertEquals("ga", KoreanRomanizer.romanize("가"));
        assertEquals("hih", KoreanRomanizer.romanize("힣"));

        // Double initial consonants and complex final consonants
        assertEquals("kka", KoreanRomanizer.romanize("까"));
        assertEquals("dalg", KoreanRomanizer.romanize("닭"));
        assertEquals("gabs", KoreanRomanizer.romanize("값"));
        assertEquals("ssang", KoreanRomanizer.romanize("쌍"));

        // Non-Hangul ASCII, digits, and compatibility Jamo are preserved unchanged in romanize()
        assertEquals("Java21-ㄱㅏ!", KoreanRomanizer.romanize("Java21-ㄱㅏ!"));
    }

    @Test
    @DisplayName("Collapse consecutive separators and trim leading or trailing hyphens in slugs")
    void testSlugNormalizationAndTrimming() {
        assertEquals("hello-world-2026", KoreanRomanizer.toSlug("  --- Hello,,,   WORLD!!! 2026 ---  "));
        assertEquals("seoul-busan", KoreanRomanizer.toSlug("@@서울   /   부산@@"));
        assertEquals("12345", KoreanRomanizer.toSlug("12345"));
    }

    @Test
    @DisplayName("Produce exact deterministic slugs for mixed Korean and English titles")
    void testMixedKoreanEnglishExactSlugs() {
        assertEquals("annyeonghaseyo-world-2026", KoreanRomanizer.toSlug("안녕하세요 World! 2026"));
        assertEquals("java-21-geureideul-modyul-gaebal", KoreanRomanizer.toSlug("Java 21 그레이들 모듈 개발"));
    }
}

package com.msp.text.jamo;

import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class KoreanJamoDecomposerTest {

    @Test
    void decomposesAndComposesBasicHangulText() {
        String decomposed = KoreanJamoDecomposer.decompose("한글");
        assertEquals("ㅎㅏㄴㄱㅡㄹ", decomposed);
        assertEquals("한글", KoreanJamoDecomposer.compose(decomposed));

        String mixed = "Hello 한글 2026!";
        String mixedDecomposed = KoreanJamoDecomposer.decompose(mixed);
        assertEquals("Hello ㅎㅏㄴㄱㅡㄹ 2026!", mixedDecomposed);
        assertEquals(mixed, KoreanJamoDecomposer.compose(mixedDecomposed));
    }

    @Test
    void handlesCompoundVowelsAndCompoundJongseongAndResyllabification() {
        assertEquals("ㄷㅏㄺ", KoreanJamoDecomposer.decompose("닭"));
        assertEquals("ㄷㅏㄹㄱ", KoreanJamoDecomposer.decomposeFully("닭"));
        assertEquals("ㄱㅗㅏ", KoreanJamoDecomposer.decomposeFully("과"));

        assertEquals("닭", KoreanJamoDecomposer.compose("ㄷㅏㄹㄱ"));
        assertEquals("닭", KoreanJamoDecomposer.compose("ㄷㅏㄺ"));
        assertEquals("과", KoreanJamoDecomposer.compose("ㄱㅗㅏ"));
        assertEquals("하나", KoreanJamoDecomposer.compose("ㅎㅏㄴㅏ"));
        assertEquals("달기", KoreanJamoDecomposer.compose("ㄷㅏㄹㄱㅣ"));
        assertEquals("아빠", KoreanJamoDecomposer.compose("ㅇㅏㅃㅏ"));
    }

    @Test
    void decomposesSingleSyllableAndExtractsChoseong() {
        Optional<JamoSyllable> han = KoreanJamoDecomposer.decomposeSyllable('한');
        assertTrue(han.isPresent());
        assertEquals(new JamoSyllable('ㅎ', 'ㅏ', 'ㄴ'), han.get());
        assertTrue(han.get().hasJongseong());
        assertEquals('한', han.get().compose());

        Optional<JamoSyllable> ga = KoreanJamoDecomposer.decomposeSyllable('가');
        assertTrue(ga.isPresent());
        assertFalse(ga.get().hasJongseong());
        assertEquals("ㄱㅏ", ga.get().toJamoString());

        assertTrue(KoreanJamoDecomposer.decomposeSyllable('A').isEmpty());
        assertEquals("ㄷㅎㅁㄱ 2026", KoreanJamoDecomposer.extractChoseong("대한민국 2026"));
    }

    @Test
    void matchesChoseongAndPartialImeJamoQueries() {
        // Choseong search
        assertTrue(KoreanJamoDecomposer.matchesPartialJamo("대한민국", "ㄷㅎ"));
        assertTrue(KoreanJamoDecomposer.matchesPartialJamo("프로그래밍", "ㅍㄹㄱ"));
        assertFalse(KoreanJamoDecomposer.matchesPartialJamo("대한민국", "ㄱㄴ"));

        // Partial IME typing
        assertTrue(KoreanJamoDecomposer.matchesPartialJamo("한글검색", "한글ㄱ"));
        assertTrue(KoreanJamoDecomposer.matchesPartialJamo("한글검색", "ㅎㅏㄴㄱ"));
        assertTrue(KoreanJamoDecomposer.matchesPartialJamo("닭볶음탕", "달"));
        assertTrue(KoreanJamoDecomposer.matchesPartialJamo("사과나무", "사고"));
        assertFalse(KoreanJamoDecomposer.matchesPartialJamo("한글검색", "한구"));

        // Mixed ASCII case-insensitive
        assertTrue(KoreanJamoDecomposer.matchesPartialJamo("Java 한글 검색", "java ㅎㄱ"));
    }

    @Test
    void rejectsNullAndInvalidSyllableInputs() {
        assertThrows(IllegalArgumentException.class, () -> KoreanJamoDecomposer.decompose(null));
        assertThrows(IllegalArgumentException.class, () -> KoreanJamoDecomposer.compose(null));
        assertThrows(IllegalArgumentException.class, () -> KoreanJamoDecomposer.extractChoseong(null));
        assertThrows(IllegalArgumentException.class, () -> KoreanJamoDecomposer.matchesPartialJamo(null, "ㄱ"));
        assertThrows(IllegalArgumentException.class, () -> KoreanJamoDecomposer.composeSyllable('ㅏ', 'ㅏ', '\0'));
        assertThrows(IllegalArgumentException.class, () -> KoreanJamoDecomposer.composeSyllable('ㄱ', 'ㄱ', '\0'));
        assertThrows(IllegalArgumentException.class, () -> KoreanJamoDecomposer.composeSyllable('ㄱ', 'ㅏ', 'ㅃ'));
    }

    @Test
    void handlesEmptyStringsAndStandaloneJamo() {
        assertEquals("", KoreanJamoDecomposer.decompose(""));
        assertEquals("", KoreanJamoDecomposer.compose(""));
        assertEquals("ㅋㅋㅋ", KoreanJamoDecomposer.compose("ㅋㅋㅋ"));
        assertEquals("ㅏㅓ", KoreanJamoDecomposer.compose("ㅏㅓ"));
        assertTrue(KoreanJamoDecomposer.matchesPartialJamo("한글", ""));
        assertFalse(KoreanJamoDecomposer.matchesPartialJamo("", "ㅎ"));
    }
}

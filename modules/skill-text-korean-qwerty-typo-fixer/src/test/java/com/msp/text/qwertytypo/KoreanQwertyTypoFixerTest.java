package com.msp.text.qwertytypo;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class KoreanQwertyTypoFixerTest {

    @Test
    void convertsCommonQwertyTyposToHangul() {
        assertEquals("한글", KoreanQwertyTypoFixer.qwertyToHangul("gksrmf"));
        assertEquals("안녕하세요", KoreanQwertyTypoFixer.qwertyToHangul("dkssudgktpdy"));
        assertEquals("대한민국", KoreanQwertyTypoFixer.qwertyToHangul("eogksalsrnr"));
        assertEquals("검색엔진 2026!", KoreanQwertyTypoFixer.qwertyToHangul("rjatordpswls 2026!"));
    }

    @Test
    void convertsCompoundVowelsAndDoubleConsonants() {
        assertEquals("와", KoreanQwertyTypoFixer.qwertyToHangul("dhk"));
        assertEquals("왜", KoreanQwertyTypoFixer.qwertyToHangul("dho"));
        assertEquals("원", KoreanQwertyTypoFixer.qwertyToHangul("dnjs"));
        assertEquals("의사", KoreanQwertyTypoFixer.qwertyToHangul("dmltk"));
        assertEquals("빨간 쌍둥이", KoreanQwertyTypoFixer.qwertyToHangul("Qkfrks Tkdenddl"));
        assertEquals("빡빡이", KoreanQwertyTypoFixer.qwertyToHangul("QkrQkrdl"));
        assertEquals("예쁜 딸기", KoreanQwertyTypoFixer.qwertyToHangul("dPQms Ekfrl"));
        assertEquals("짜장면", KoreanQwertyTypoFixer.qwertyToHangul("Wkwkdaus"));
    }

    @Test
    void handlesCompoundJongseongAndSyllableSplitting() {
        assertEquals("닭", KoreanQwertyTypoFixer.qwertyToHangul("ekfr"));
        assertEquals("달기", KoreanQwertyTypoFixer.qwertyToHangul("ekfrl"));
        assertEquals("닭고기", KoreanQwertyTypoFixer.qwertyToHangul("ekfrrhrl"));
        assertEquals("없어요", KoreanQwertyTypoFixer.qwertyToHangul("djqtdjdy"));
        assertEquals("앉아", KoreanQwertyTypoFixer.qwertyToHangul("dkswdk"));
    }

    @Test
    void convertsHangulBackToQwertyIncludingEnglishTypos() {
        assertEquals("hello", KoreanQwertyTypoFixer.hangulToQwerty("ㅗ디ㅣㅐ"));
        assertEquals("gksrmf", KoreanQwertyTypoFixer.hangulToQwerty("한글"));
        assertEquals("dkssudgktpdy", KoreanQwertyTypoFixer.hangulToQwerty("안녕하세요"));
        assertEquals("ekfr", KoreanQwertyTypoFixer.hangulToQwerty("닭"));
        assertEquals("dPQms Ekfrl", KoreanQwertyTypoFixer.hangulToQwerty("예쁜 딸기"));
    }

    @Test
    void supportsRoundTripAndPreservesNonMappedCharacters() {
        String original = "자바 21 한글 검색! (2.0)";
        String qwerty = KoreanQwertyTypoFixer.hangulToQwerty(original);
        assertEquals(original, KoreanQwertyTypoFixer.qwertyToHangul(qwerty));
        assertEquals("", KoreanQwertyTypoFixer.qwertyToHangul(""));
        assertEquals("", KoreanQwertyTypoFixer.hangulToQwerty(""));
        assertTrue(KoreanQwertyTypoFixer.containsConvertibleQwerty("gksrmf"));
        assertFalse(KoreanQwertyTypoFixer.containsConvertibleQwerty("12345!@#"));
    }

    @Test
    void rejectsNullInputs() {
        assertThrows(NullPointerException.class, () -> KoreanQwertyTypoFixer.qwertyToHangul(null));
        assertThrows(NullPointerException.class, () -> KoreanQwertyTypoFixer.hangulToQwerty(null));
        assertThrows(NullPointerException.class, () -> KoreanQwertyTypoFixer.containsConvertibleQwerty(null));
    }
}

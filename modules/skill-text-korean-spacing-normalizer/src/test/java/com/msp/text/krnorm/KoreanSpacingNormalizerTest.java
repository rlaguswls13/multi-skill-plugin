package com.msp.text.krnorm;

import org.junit.jupiter.api.Test;

import java.text.Normalizer;

import static org.junit.jupiter.api.Assertions.*;

class KoreanSpacingNormalizerTest {

    @Test
    void convertsFullWidthAsciiAndIdeographicSpaces() {
        String input = "　ＡＢＣ１２３　한글（테스트）！　";
        assertEquals("ABC123 한글(테스트)!", KoreanSpacingNormalizer.normalize(input));
        assertEquals("Price: 1000₩", KoreanSpacingNormalizer.toHalfWidth("Ｐｒｉｃｅ：　１０００￦"));
    }

    @Test
    void normalizesSmartQuotesAndDashes() {
        String input = "“한글” — ‘테스트’ – 2026−01";
        assertEquals("\"한글\" - '테스트' - 2026-01", KoreanSpacingNormalizer.normalize(input));
    }

    @Test
    void stripsInvisibleControlAndZeroWidthCharacters() {
        String input = "\uFEFF한\u200B글\u200D\u00AD\u202E검색\u0007엔진\u2060";
        assertEquals("한글검색엔진", KoreanSpacingNormalizer.normalize(input));
        assertEquals("abc", KoreanSpacingNormalizer.stripInvisible("\u0000a\u200Bb\uFEFFc\u001F"));
    }

    @Test
    void collapsesWhitespaceAndSupportsPreserveNewlinesMode() {
        String multiline = "  첫째\t\t줄  \r\n\r\n\r\n  둘째　　줄  \n   셋째\u00A0줄  ";
        assertEquals("첫째 줄 둘째 줄 셋째 줄", KoreanSpacingNormalizer.normalize(multiline));

        KoreanSpacingNormalizer multilineNorm = KoreanSpacingNormalizer.builder()
                .preserveNewlines(true)
                .build();
        assertEquals("첫째 줄\n\n둘째 줄\n셋째 줄", multilineNorm.apply(multiline));
    }

    @Test
    void normalizesMacOsNfdHangulToNfc() {
        String nfd = Normalizer.normalize("한글정규화", Normalizer.Form.NFD);
        assertNotEquals("한글정규화", nfd);
        assertEquals("한글정규화", KoreanSpacingNormalizer.normalize(nfd));
    }

    @Test
    void handlesEmptyAndRejectsNullInput() {
        assertEquals("", KoreanSpacingNormalizer.normalize(""));
        assertEquals("", KoreanSpacingNormalizer.normalize("   \t\u3000\u200B  "));
        assertThrows(NullPointerException.class, () -> KoreanSpacingNormalizer.normalize(null));
        assertThrows(NullPointerException.class, () -> KoreanSpacingNormalizer.toHalfWidth(null));
        assertThrows(NullPointerException.class, () -> KoreanSpacingNormalizer.stripInvisible(null));
    }
}

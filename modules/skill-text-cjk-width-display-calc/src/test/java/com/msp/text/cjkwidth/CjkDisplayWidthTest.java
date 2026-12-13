package com.msp.text.cjkwidth;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CjkDisplayWidthTest {

    @Test
    void calculatesAsciiHangulCjkFullwidthAndHalfwidthWidths() {
        assertEquals(5, CjkDisplayWidth.displayWidth("hello"));
        assertEquals(4, CjkDisplayWidth.displayWidth("한글"));
        assertEquals(5, CjkDisplayWidth.displayWidth("漢字A")); // 漢(2)+字(2)+A(1)=5
        assertEquals(6, CjkDisplayWidth.displayWidth("日本語"));
        assertEquals(6, CjkDisplayWidth.displayWidth("ＡＢＣ")); // Fullwidth ABC = 2*3
        assertEquals(3, CjkDisplayWidth.displayWidth("\uFF71\uFF72\uFF73")); // Halfwidth Katakana ｱｲｳ = 1*3
    }

    @Test
    void treatsCombiningMarksZeroWidthAndControlCharsAsZeroWidth() {
        assertEquals(4, CjkDisplayWidth.displayWidth("cafe\u0301")); // c(1)+a(1)+f(1)+e(1)+accent(0)
        assertEquals(2, CjkDisplayWidth.displayWidth("\u200B\uFEFFAB\u00AD"));
        assertEquals(0, CjkDisplayWidth.codePointWidth('\n'));
        assertEquals(0, CjkDisplayWidth.codePointWidth(0x200B));
    }

    @Test
    void ignoresAnsiEscapeSequencesInDisplayWidth() {
        String colored = "\u001B[1;32m한글OK\u001B[0m";
        assertEquals(6, CjkDisplayWidth.displayWidth(colored)); // 한(2)+글(2)+O(1)+K(1)
        assertTrue(CjkDisplayWidth.rawDisplayWidth(colored) > 6);

        String oscLink = "\u001B]8;;https://example.com\u0007링크\u001B]8;;\u0007";
        assertEquals(4, CjkDisplayWidth.displayWidth(oscLink));
    }

    @Test
    void handlesWideEmojisZwjAndFlagsCorrectly() {
        assertEquals(2, CjkDisplayWidth.displayWidth("\uD83D\uDE80")); // 🚀
        assertEquals(2, CjkDisplayWidth.displayWidth("\uD83C\uDDF0\uD83C\uDDF7")); // 🇰🇷
        String family = "\uD83D\uDC68\u200D\uD83D\uDC69\u200D\uD83D\uDC67"; // 👨‍👩‍👧
        assertEquals(2, CjkDisplayWidth.displayWidth(family));
    }

    @Test
    void padsAndCentersAlignedToDisplayColumns() {
        assertEquals("한글    ", CjkDisplayWidth.padRight("한글", 8));
        assertEquals("    한글", CjkDisplayWidth.padLeft("한글", 8));
        assertEquals("  한글  ", CjkDisplayWidth.center("한글", 8));
        assertEquals(8, CjkDisplayWidth.displayWidth(CjkDisplayWidth.padRight("\u001B[31m한글\u001B[0m", 8)));
    }

    @Test
    void truncatesWithoutSplittingWideCharactersOrBreakingAnsi() {
        // "한글테스트" width = 10. maxWidth = 6 with ".." (width 2) -> budget = 4 -> "한글.."
        assertEquals("한글..", CjkDisplayWidth.truncate("한글테스트", 6, ".."));
        // Odd budget: maxWidth = 5 with ".." (width 2) -> budget = 3 -> only "한" (2) fits, "글" (2) would make 4 > 3
        assertEquals("한..", CjkDisplayWidth.truncate("한글테스트", 5, ".."));
        assertEquals("한글", CjkDisplayWidth.truncate("한글", 4, ".."));

        String coloredTruncated = CjkDisplayWidth.truncate("\u001B[33m한글테스트\u001B[0m", 6, "..");
        assertTrue(coloredTruncated.endsWith("\u001B[0m.."));
        assertEquals(6, CjkDisplayWidth.displayWidth(coloredTruncated));
    }

    @Test
    void validatesInvalidArguments() {
        assertThrows(NullPointerException.class, () -> CjkDisplayWidth.displayWidth(null));
        assertThrows(IllegalArgumentException.class, () -> CjkDisplayWidth.padRight("a", -1));
        assertThrows(IllegalArgumentException.class, () -> CjkDisplayWidth.padRight("a", 5, '\n'));
        assertThrows(IllegalArgumentException.class, () -> CjkDisplayWidth.truncate("abc", -1, ".."));
    }
}

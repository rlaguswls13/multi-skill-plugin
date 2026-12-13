package com.msp.text.grapheme;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class GraphemeClusterSplitterTest {

    @Test
    void splitsZwjEmojiSequencesAsSingleGraphemes() {
        String family = "\uD83D\uDC68\u200D\uD83D\uDC69\u200D\uD83D\uDC67\u200D\uD83D\uDC66"; // 👨‍👩‍👧‍👦
        String technologist = "\uD83D\uDC69\u200D\uD83D\uDCBB"; // 👩‍💻
        String text = "Hi" + family + technologist + "!";

        List<String> clusters = GraphemeClusterSplitter.split(text);
        assertEquals(List.of("H", "i", family, technologist, "!"), clusters);
        assertEquals(5, GraphemeClusterSplitter.count(text));
    }

    @Test
    void splitsRegionalIndicatorFlagsInPairs() {
        String kr = "\uD83C\uDDF0\uD83C\uDDF7"; // 🇰🇷
        String us = "\uD83C\uDDFA\uD83C\uDDF8"; // 🇺🇸
        String text = kr + us + "KR";

        List<String> clusters = GraphemeClusterSplitter.split(text);
        assertEquals(List.of(kr, us, "K", "R"), clusters);
        assertEquals(4, GraphemeClusterSplitter.count(text));
    }

    @Test
    void preservesCombiningMarksSkinTonesAndKeycaps() {
        String decomposedCafe = "cafe\u0301"; // e + combining acute accent
        String waveDark = "\uD83D\uDC4B\uD83C\uDFFF"; // 👋🏿
        String keycapOne = "1\uFE0F\u20E3"; // 1️⃣

        assertEquals(List.of("c", "a", "f", "e\u0301"), GraphemeClusterSplitter.split(decomposedCafe));
        assertEquals(List.of(waveDark, keycapOne), GraphemeClusterSplitter.split(waveDark + keycapOne));
    }

    @Test
    void handlesHangulJamoAndCrlfCorrectly() {
        String nfdHangul = "\u1112\u1161\u11AB\u1100\u1173\u11AF"; // NFD "한글"
        assertEquals(2, GraphemeClusterSplitter.count(nfdHangul));

        List<String> crlf = GraphemeClusterSplitter.split("a\r\nb");
        assertEquals(List.of("a", "\r\n", "b"), crlf);
    }

    @Test
    void slicesAndTruncatesWithoutBreakingClusters() {
        String rocket = "\uD83D\uDE80";
        String family = "\uD83D\uDC68\u200D\uD83D\uDC69\u200D\uD83D\uDC67\u200D\uD83D\uDC66";
        String text = "A" + family + rocket + "한글";

        assertEquals(family + rocket, GraphemeClusterSplitter.substring(text, 1, 3));
        assertEquals(rocket + "한글", GraphemeClusterSplitter.substring(text, 2));
        assertEquals("A" + family + "…", GraphemeClusterSplitter.truncate(text, 3, "…"));
        assertEquals(text, GraphemeClusterSplitter.truncate(text, 5, "…"));
        assertEquals("", GraphemeClusterSplitter.truncate(text, 0, "…"));
        assertEquals("..", GraphemeClusterSplitter.truncate(text, 2, "..."));
    }

    @Test
    void reversesPreservingGraphemeIntegrity() {
        String kr = "\uD83C\uDDF0\uD83C\uDDF7";
        String text = "e\u0301" + kr + "A";
        assertEquals("A" + kr + "e\u0301", GraphemeClusterSplitter.reverse(text));
        assertEquals(kr, GraphemeClusterSplitter.graphemeAt(text, 1));
    }

    @Test
    void validatesEmptyAndInvalidInputs() {
        assertEquals(List.of(), GraphemeClusterSplitter.split(""));
        assertEquals(0, GraphemeClusterSplitter.count(""));
        assertEquals("", GraphemeClusterSplitter.reverse(""));

        assertThrows(NullPointerException.class, () -> GraphemeClusterSplitter.split(null));
        assertThrows(IllegalArgumentException.class, () -> GraphemeClusterSplitter.truncate("abc", -1, "..."));
        assertThrows(IndexOutOfBoundsException.class, () -> GraphemeClusterSplitter.substring("abc", 1, 5));
        assertThrows(IndexOutOfBoundsException.class, () -> GraphemeClusterSplitter.graphemeAt("abc", 3));
    }
}

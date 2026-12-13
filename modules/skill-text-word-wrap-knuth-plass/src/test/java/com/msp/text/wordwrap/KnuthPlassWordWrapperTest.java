package com.msp.text.wordwrap;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class KnuthPlassWordWrapperTest {

    @Test
    void knuthPlassAchievesLowerSquaredRaggednessThanGreedy() {
        String text = "aaa bbb cc dddddd eeeeeee";
        KnuthPlassWordWrapper kp = KnuthPlassWordWrapper.builder().maxWidth(10).mode(WordWrapMode.KNUTH_PLASS).build();
        KnuthPlassWordWrapper greedy = KnuthPlassWordWrapper.builder().maxWidth(10).mode(WordWrapMode.GREEDY).build();

        List<String> kpLines = kp.wrapLines(text);
        List<String> greedyLines = greedy.wrapLines(text);

        // Greedy: ["aaa bbb cc" (slack 0), "dddddd" (slack 4 -> 16), "eeeeeee" (last -> 0)] => cost 16
        assertEquals(List.of("aaa bbb cc", "dddddd", "eeeeeee"), greedyLines);
        assertEquals(16L, greedy.computeRaggednessCost(greedyLines));

        // Knuth-Plass: ["aaa bbb" (slack 3 -> 9), "cc dddddd" (slack 1 -> 1), "eeeeeee" (last -> 0)] => cost 10
        assertEquals(List.of("aaa bbb", "cc dddddd", "eeeeeee"), kpLines);
        assertEquals(10L, kp.computeRaggednessCost(kpLines));
        assertTrue(kp.computeRaggednessCost(kpLines) < greedy.computeRaggednessCost(greedyLines));
    }

    @Test
    void preservesExplicitParagraphBreaksAndBlankLines() {
        String text = "First paragraph here.\n\nSecond paragraph\nThird line.";
        List<String> lines = KnuthPlassWordWrapper.wrapLines(text, 15);
        assertEquals(List.of("First paragraph", "here.", "", "Second", "paragraph", "Third line."), lines);
    }

    @Test
    void handlesLongWordsWithAndWithoutBreaking() {
        String text = "ok supercalifragilistic end";

        // Default: do not break long words
        List<String> intact = KnuthPlassWordWrapper.wrapLines(text, 8);
        assertEquals(List.of("ok", "supercalifragilistic", "end"), intact);

        // With breakLongWords = true
        KnuthPlassWordWrapper breaker = KnuthPlassWordWrapper.builder()
                .maxWidth(8)
                .breakLongWords(true)
                .build();
        List<String> broken = breaker.wrapLines(text);
        assertTrue(broken.stream().allMatch(line -> line.length() <= 8));
        assertEquals("ok supercalifragilistic end", String.join("", broken).replace(" ", "")
                .replace("ok", "ok ").replace("end", " end"));
    }

    @Test
    void supportsCustomWidthFunctionAndLineSeparator() {
        // Double-width calculator (e.g. simulating CJK width where each char = 2)
        KnuthPlassWordWrapper custom = KnuthPlassWordWrapper.builder()
                .maxWidth(8)
                .lineSeparator("\r\n")
                .widthFunction(s -> s.length() * 2)
                .build();

        String wrapped = custom.wrap("한글 문장 줄바꿈");
        // "한글" (4), "문장" (4) -> 4+1+4=9 > 8, so each wraps on its own line
        assertEquals("한글\r\n문장\r\n줄바꿈", wrapped);
    }

    @Test
    void handlesEmptySingleWordAndGreedyConvenience() {
        assertEquals("", KnuthPlassWordWrapper.wrap("", 10));
        assertEquals(List.of(), KnuthPlassWordWrapper.wrapLines("", 10));
        assertEquals("hello", KnuthPlassWordWrapper.wrap("hello", 10));
        assertEquals("aaa bbb cc\ndddddd\neeeeeee", KnuthPlassWordWrapper.wrapGreedy("aaa bbb cc dddddd eeeeeee", 10));
    }

    @Test
    void validatesInvalidInputs() {
        assertThrows(NullPointerException.class, () -> KnuthPlassWordWrapper.wrap(null, 10));
        assertThrows(IllegalArgumentException.class, () -> KnuthPlassWordWrapper.builder().maxWidth(0));
        assertThrows(IllegalArgumentException.class, () -> KnuthPlassWordWrapper.builder().maxWidth(-5));
        assertThrows(NullPointerException.class, () -> KnuthPlassWordWrapper.builder().mode(null));
    }
}

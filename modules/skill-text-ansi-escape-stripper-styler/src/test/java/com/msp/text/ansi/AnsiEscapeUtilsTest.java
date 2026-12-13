package com.msp.text.ansi;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class AnsiEscapeUtilsTest {

    @Test
    void stripsCsiOscAndCursorControlSequences() {
        String colored = "\u001B[1;31mERROR\u001B[0m: \u001B[38;2;100;200;255mhello\u001B[0m";
        assertEquals("ERROR: hello", AnsiEscapeUtils.strip(colored));
        assertTrue(AnsiEscapeUtils.containsAnsi(colored));
        assertEquals(12, AnsiEscapeUtils.visibleLength(colored));

        // OSC 8 hyperlink with BEL and ST terminators
        String oscBel = "\u001B]8;;https://example.com\u0007Click\u001B]8;;\u0007";
        String oscSt = "\u001B]0;Window Title\u001B\\Body";
        assertEquals("Click", AnsiEscapeUtils.strip(oscBel));
        assertEquals("Body", AnsiEscapeUtils.strip(oscSt));
    }

    @Test
    void buildsStyledStringsWithColorsAttributes256AndRgb() {
        String styled = AnsiEscapeUtils.style()
                .bold()
                .underline()
                .fg(AnsiColor.BRIGHT_GREEN)
                .bg(AnsiColor.BLACK)
                .apply("PASS");
        assertEquals("\u001B[1;4;92;40mPASS\u001B[0m", styled);

        String rgbStyled = AnsiEscapeUtils.style()
                .italic()
                .fgRgb(255, 128, 0)
                .bg256(236)
                .apply("WARN");
        assertEquals("\u001B[3;38;2;255;128;0;48;5;236mWARN\u001B[0m", rgbStyled);
    }

    @Test
    void parsesSgrStyledSpansAccurately() {
        String input = "Normal "
                + AnsiEscapeUtils.style().bold().fg(AnsiColor.RED).apply("Alert")
                + " "
                + AnsiEscapeUtils.style().fg256(45).underline().apply("Link");

        List<AnsiSpan> spans = AnsiEscapeUtils.parseSpans(input);
        assertEquals(4, spans.size());

        assertEquals("Normal ", spans.get(0).text());
        assertTrue(spans.get(0).style().isPlain());

        assertEquals("Alert", spans.get(1).text());
        assertTrue(spans.get(1).style().bold());
        assertEquals("31", spans.get(1).style().foregroundCode());

        assertEquals(" ", spans.get(2).text());
        assertTrue(spans.get(2).style().isPlain());

        assertEquals("Link", spans.get(3).text());
        assertTrue(spans.get(3).style().underline());
        assertEquals("38;5;45", spans.get(3).style().foregroundCode());
    }

    @Test
    void parsesRgbAndPartialResetSgrCodes() {
        String input = "\u001B[1;3;38;2;10;20;30mBoldItalic\u001B[22;39mOnlyItalic\u001B[0mPlain";
        List<AnsiSpan> spans = AnsiEscapeUtils.parseSpans(input);

        assertEquals(3, spans.size());
        assertTrue(spans.get(0).style().bold());
        assertTrue(spans.get(0).style().italic());
        assertEquals("38;2;10;20;30", spans.get(0).style().foregroundCode());

        assertFalse(spans.get(1).style().bold());
        assertTrue(spans.get(1).style().italic());
        assertNull(spans.get(1).style().foregroundCode());

        assertTrue(spans.get(2).style().isPlain());
    }

    @Test
    void handlesPlainTextEmptyStringAndNoOpStyler() {
        assertFalse(AnsiEscapeUtils.containsAnsi("plain text"));
        assertEquals("plain text", AnsiEscapeUtils.strip("plain text"));
        assertEquals(List.of(), AnsiEscapeUtils.parseSpans(""));
        assertEquals("raw", AnsiEscapeUtils.style().apply("raw"));
        assertEquals("", AnsiEscapeUtils.style().bold().apply(""));
    }

    @Test
    void validatesNullAndOutOfRangeColorArguments() {
        assertThrows(NullPointerException.class, () -> AnsiEscapeUtils.strip(null));
        assertThrows(NullPointerException.class, () -> AnsiEscapeUtils.parseSpans(null));
        assertThrows(IllegalArgumentException.class, () -> AnsiEscapeUtils.style().fg256(256));
        assertThrows(IllegalArgumentException.class, () -> AnsiEscapeUtils.style().bg256(-1));
        assertThrows(IllegalArgumentException.class, () -> AnsiEscapeUtils.style().fgRgb(256, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> AnsiEscapeUtils.style().bgRgb(0, -1, 0));
    }
}

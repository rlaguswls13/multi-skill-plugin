package com.msp.sys.sidediff;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CliSideBySideDiffViewerTest {

    @Test
    void marksEqualModifiedAndAddedLines() {
        String diff = CliSideBySideDiffViewer.render("alpha\nbeta", "alpha\nBETA\ngamma", 8, false);
        String[] lines = diff.split("\n");
        assertEquals(3, lines.length);
        assertTrue(lines[0].contains("   "));
        assertTrue(lines[1].contains(" | "));
        assertTrue(lines[2].contains(" > "));
    }

    @Test
    void emitsAnsiColorsWhenEnabledAndTruncatesLongLines() {
        String diff = CliSideBySideDiffViewer.render("abcdefghij", "xy", 6, true);
        assertTrue(diff.contains("\u001B[33m"));
        assertTrue(diff.contains("abcde~"));
    }

    @Test
    void rejectsTooNarrowColumnWidth() {
        assertThrows(IllegalArgumentException.class,
                () -> CliSideBySideDiffViewer.render("a", "b", 2, false));
    }
}

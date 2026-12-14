package com.msp.sys.filenamesanitizer;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

class CrossOsFilenameSanitizerTest {

    @Test
    void replacesIllegalCharsAndPathTraversal() {
        String clean = CrossOsFilenameSanitizer.sanitize("../../etc/passwd:evil*?.txt");
        assertFalse(clean.contains("/"));
        assertFalse(clean.contains(".."));
        assertFalse(clean.contains(":"));
        assertFalse(clean.contains("*"));
        assertTrue(clean.endsWith(".txt"));
    }

    @Test
    void prefixesWindowsReservedDeviceNames() {
        assertEquals("_CON.txt", CrossOsFilenameSanitizer.sanitize("CON.txt"));
        assertEquals("_nul", CrossOsFilenameSanitizer.sanitize("nul"));
        assertEquals("_COM1.log", CrossOsFilenameSanitizer.sanitize("COM1.log"));
    }

    @Test
    void stripsTrailingDotsSpacesAndLeadingDots() {
        assertEquals("report", CrossOsFilenameSanitizer.sanitize("..report...   "));
    }

    @Test
    void truncatesLongKoreanUtf8FilenamesPreservingExtension() {
        String longKorean = "보고서".repeat(60) + ".pdf";
        String clean = CrossOsFilenameSanitizer.sanitize(longKorean, "_", 64);
        assertTrue(clean.getBytes(StandardCharsets.UTF_8).length <= 64);
        assertTrue(clean.endsWith(".pdf"));
    }

    @Test
    void fallsBackToUnnamedForBlankInput() {
        assertEquals("unnamed", CrossOsFilenameSanitizer.sanitize("   "));
        assertEquals("unnamed", CrossOsFilenameSanitizer.sanitize(null));
    }
}

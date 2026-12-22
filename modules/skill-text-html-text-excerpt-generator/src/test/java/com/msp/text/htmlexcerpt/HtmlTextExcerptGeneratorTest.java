package com.msp.text.htmlexcerpt;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class HtmlTextExcerptGeneratorTest {

    @Test
    void stripsScriptAndStyleAndDecodesEntities() {
        String html = "<html><head><style>body{color:red}</style><script>alert(1)</script></head>"
                + "<body><h1>Java &amp; Kotlin</h1><p>Fast runtime</p></body></html>";
        assertEquals("Java & Kotlin Fast runtime", HtmlTextExcerptGenerator.extractPlainText(html));
    }

    @Test
    void highlightsQueryInsideBoundedExcerptWindow() {
        String html = "<p>The quick brown fox jumps over the lazy dog in the quiet forest.</p>";
        String excerpt = HtmlTextExcerptGenerator.generateExcerpt(html, "fox", 25);
        assertTrue(excerpt.contains("<mark>fox</mark>"));
        assertTrue(excerpt.startsWith("...") || excerpt.endsWith("..."));
    }

    @Test
    void rejectsNonPositiveMaxLength() {
        assertThrows(IllegalArgumentException.class,
                () -> HtmlTextExcerptGenerator.generateExcerpt("<p>hi</p>", "hi", 0));
    }
}

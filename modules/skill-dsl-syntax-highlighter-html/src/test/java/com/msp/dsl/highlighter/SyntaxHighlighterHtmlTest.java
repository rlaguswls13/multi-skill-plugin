package com.msp.dsl.highlighter;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SyntaxHighlighterHtmlTest {

    @Test
    void highlightsKeywordsStringsNumbersAndComments() {
        String html = SyntaxHighlighterHtml.highlightJava("return \"hi\" + 42; // ok");
        assertTrue(html.contains("<span class=\"hl-keyword\">return</span>"));
        assertTrue(html.contains("<span class=\"hl-string\">&quot;hi&quot;</span>"));
        assertTrue(html.contains("<span class=\"hl-number\">42</span>"));
        assertTrue(html.contains("<span class=\"hl-comment\">// ok</span>"));
    }

    @Test
    void escapesHtmlTagsToPreventXss() {
        String html = SyntaxHighlighterHtml.highlightJava("if (a < b) { String s = \"<script>\"; }");
        assertFalse(html.contains("<script>"));
        assertTrue(html.contains("&lt;script&gt;"));
    }

    @Test
    void handlesNullAndEmptyInput() {
        assertEquals("", SyntaxHighlighterHtml.highlightJava(null));
        assertEquals("", SyntaxHighlighterHtml.highlightJava(""));
    }
}

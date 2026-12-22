package com.msp.text.mdstrip;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MarkdownToPlainStripperTest {

    @Test
    void stripsHeadingsBoldLinksAndImages() {
        String md = "# Welcome\nSee **[Docs](https://example.com)** and ![Logo](logo.png).";
        String plain = MarkdownToPlainStripper.strip(md);
        assertEquals("Welcome\nSee Docs and Logo.", plain);
    }

    @Test
    void stripsBlockquotesListsAndCodeFences() {
        String md = "> Quote line\n- Item 1\n1. Item 2\n```java\nint x = 1;\n```";
        String plain = MarkdownToPlainStripper.strip(md);
        assertTrue(plain.contains("Quote line"));
        assertTrue(plain.contains("Item 1"));
        assertTrue(plain.contains("int x = 1;"));
        assertFalse(plain.contains("```"));
    }

    @Test
    void rejectsNullInput() {
        assertThrows(NullPointerException.class, () -> MarkdownToPlainStripper.strip(null));
    }
}

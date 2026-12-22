package com.msp.text.frontmatter;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MarkdownFrontmatterParserTest {

    @Test
    void parsesYamlFrontmatterAndBody() {
        String md = "---\ntitle: \"Hello World\"\nauthor: Alice\n---\n# Heading\nBody text.";
        var doc = MarkdownFrontmatterParser.parse(md);
        assertEquals(MarkdownFrontmatterParser.Format.YAML, doc.format());
        assertEquals("Hello World", doc.metadata().get("title"));
        assertEquals("Alice", doc.metadata().get("author"));
        assertEquals("# Heading\nBody text.", doc.body());
    }

    @Test
    void parsesTomlFrontmatter() {
        String md = "+++\ntitle = 'Release Notes'\ndraft = false\n+++\nContent";
        var doc = MarkdownFrontmatterParser.parse(md);
        assertEquals(MarkdownFrontmatterParser.Format.TOML, doc.format());
        assertEquals("Release Notes", doc.metadata().get("title"));
        assertEquals("false", doc.metadata().get("draft"));
        assertEquals("Content", doc.body());
    }

    @Test
    void returnsNoneWhenNoFrontmatterPresent() {
        var doc = MarkdownFrontmatterParser.parse("# Just Markdown\nNo header");
        assertEquals(MarkdownFrontmatterParser.Format.NONE, doc.format());
        assertTrue(doc.metadata().isEmpty());
        assertTrue(doc.body().startsWith("# Just Markdown"));
    }
}

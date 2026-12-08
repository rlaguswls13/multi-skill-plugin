package com.msp.toc;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class TocExtractorTest {

    @Test
    @DisplayName("Extract headings and generate slug anchors properly")
    void testExtractHeadings() {
        String md = """
                # Introduction
                Welcome to the documentation.
                
                ## Getting Started
                How to get started.
                
                ### Installation
                Steps to install.
                
                ```java
                // # This is a comment, not a heading
                public class Main {}
                ```
                
                ## Getting Started
                Another section with same name.
                
                # Conclusion
                """;

        List<TocItem> items = TocExtractor.extract(md);
        assertEquals(5, items.size());

        assertEquals(new TocItem(1, "Introduction", "introduction"), items.get(0));
        assertEquals(new TocItem(2, "Getting Started", "getting-started"), items.get(1));
        assertEquals(new TocItem(3, "Installation", "installation"), items.get(2));
        assertEquals(new TocItem(2, "Getting Started", "getting-started-1"), items.get(3)); // Duplicate deduplicated
        assertEquals(new TocItem(1, "Conclusion", "conclusion"), items.get(4));
    }

    @Test
    @DisplayName("Generate TOC markdown with correct indentation")
    void testGenerateTocMarkdown() {
        String md = """
                # Title
                ## Subtitle 1
                ### Deep Subtitle
                ## Subtitle 2
                """;

        String toc = TocExtractor.generateTocMarkdown(md);
        String expected = """
                - [Title](#title)
                  - [Subtitle 1](#subtitle-1)
                    - [Deep Subtitle](#deep-subtitle)
                  - [Subtitle 2](#subtitle-2)""".stripIndent();

        assertEquals(expected.replace("\r\n", "\n"), toc.replace("\r\n", "\n"));
    }

    @Test
    @DisplayName("Handle null, blank, and heading-free markdown gracefully")
    void testEmptyBlankAndNoHeadingMarkdown() {
        assertTrue(TocExtractor.extract(null).isEmpty());
        assertTrue(TocExtractor.extract("").isEmpty());
        assertTrue(TocExtractor.extract("   \n\t  ").isEmpty());
        assertTrue(TocExtractor.extract("Just plain text\nwithout any headings.").isEmpty());

        assertEquals("", TocExtractor.generateTocMarkdown(null));
        assertEquals("", TocExtractor.generateTocMarkdown("   "));
        assertEquals("", TocExtractor.generateTocMarkdown("No headings here"));
    }

    @Test
    @DisplayName("Strip markdown formatting, ignore tilde fences, and support Korean slugs")
    void testStripFormattingTildeFenceAndUnicodeSlugs() {
        String md = """
                # **Bold** and `Inline` [Guide](https://example.com) ###
                ~~~bash
                # Ignored inside tilde fence
                ~~~
                ## 한글 제목 테스트!
                """;

        List<TocItem> items = TocExtractor.extract(md);
        assertEquals(2, items.size());
        assertEquals(new TocItem(1, "Bold and Inline Guide", "bold-and-inline-guide"), items.get(0));
        assertEquals(new TocItem(2, "한글 제목 테스트!", "한글-제목-테스트"), items.get(1));
    }

    @Test
    @DisplayName("Enforce H1-H6 boundaries, triple duplicates, and non-H1 base level indentation")
    void testHeadingBoundariesAndNonH1BaseLevel() {
        String md = """
                ## Section
                ###### Deepest Level
                ####### Not A Heading
                ## Section
                ## Section
                """;

        List<TocItem> items = TocExtractor.extract(md);
        assertEquals(4, items.size());
        assertEquals(2, items.get(0).level());
        assertEquals(6, items.get(1).level());
        assertEquals("section-1", items.get(2).anchor());
        assertEquals("section-2", items.get(3).anchor());

        String toc = TocExtractor.generateTocMarkdown("## Parent\n### Child");
        assertEquals("- [Parent](#parent)\n  - [Child](#child)", toc.replace("\r\n", "\n"));
    }

    @Test
    @DisplayName("Validate TocItem invariants, clamping, and slug edge cases")
    void testTocItemValidationAndSlugEdgeCases() {
        assertThrows(NullPointerException.class, () -> new TocItem(1, null, "anchor"));
        assertThrows(NullPointerException.class, () -> new TocItem(1, "Title", null));

        TocItem item = new TocItem(1, "Top", "top");
        assertEquals("- [Top](#top)", item.toMarkdown(3));

        assertEquals("", TocExtractor.generateSlug(null));
        assertEquals("", TocExtractor.generateSlug("   "));
        assertEquals("", TocExtractor.generateSlug("!!!???"));
        assertEquals("v20-release", TocExtractor.generateSlug("V2.0  Release!"));

        List<TocItem> extracted = TocExtractor.extract("# Immutable");
        assertThrows(UnsupportedOperationException.class, () -> extracted.add(item));
    }
}

package com.msp.dsl.mdbuilder;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class MarkdownDocumentBuilderTest {

    @Test
    void buildsStructuredDocumentWithEscapedTableAndCallout() {
        String md = new MarkdownDocumentBuilder()
                .heading(1, "Release Notes")
                .callout("NOTE", "Zero 3rd-party deps")
                .table(List.of("Expr", "Result"), List.of(List.of("a | b", "true")))
                .codeBlock("java", "int x = 1;")
                .build();

        assertTrue(md.startsWith("# Release Notes"));
        assertTrue(md.contains("> [!NOTE]\n> Zero 3rd-party deps"));
        assertTrue(md.contains("| a \\| b | true |"));
        assertTrue(md.contains("```java\nint x = 1;\n```"));
    }

    @Test
    void buildsBulletListsAndParagraphs() {
        String md = new MarkdownDocumentBuilder()
                .paragraph("Summary")
                .bulletList(List.of("one", "two"))
                .build();
        assertTrue(md.contains("- one\n- two"));
    }

    @Test
    void rejectsInvalidHeadingLevel() {
        assertThrows(IllegalArgumentException.class, () -> new MarkdownDocumentBuilder().heading(7, "Bad"));
    }
}

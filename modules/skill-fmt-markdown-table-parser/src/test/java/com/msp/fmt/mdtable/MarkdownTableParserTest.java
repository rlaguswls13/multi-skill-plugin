package com.msp.fmt.mdtable;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class MarkdownTableParserTest {

    @Test
    void parsesHeadersAlignmentsAndRows() {
        String md = """
                | Name | Score | Status |
                | :--- | :---: | ---: |
                | Alice | 95 | PASS |
                | Bob | 88 | PASS |
                """;
        var table = MarkdownTableParser.parse(md);
        assertEquals(List.of("Name", "Score", "Status"), table.headers());
        assertEquals(List.of(
                MarkdownTableParser.Alignment.LEFT,
                MarkdownTableParser.Alignment.CENTER,
                MarkdownTableParser.Alignment.RIGHT), table.alignments());
        assertEquals(2, table.rows().size());
        assertEquals("95", table.rows().get(0).get("Score"));
    }

    @Test
    void handlesEscapedPipesInsideCells() {
        String md = "| Expr | Meaning |\n| --- | --- |\n| a \\| b | OR |";
        var table = MarkdownTableParser.parse(md);
        assertEquals("a | b", table.rows().get(0).get("Expr"));
    }

    @Test
    void rejectsMalformedSeparatorRow() {
        assertThrows(IllegalArgumentException.class,
                () -> MarkdownTableParser.parse("| A | B |\n| not | sep |"));
    }
}

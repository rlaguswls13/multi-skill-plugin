package com.msp.fmt.asciidoc;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AsciiDocHeaderTocParserTest {

    @Test
    void extractsTitleAttributesSectionsAndSourceBlocks() {
        String adoc = """
                = Architecture Guide
                :author: Jane Doe
                :revnumber: 2.0

                == Overview
                === Modules

                [source,java]
                ----
                System.out.println("ok");
                ----
                """;
        var doc = AsciiDocHeaderTocParser.parse(adoc);
        assertEquals("Architecture Guide", doc.title());
        assertEquals("Jane Doe", doc.attributes().get("author"));
        assertEquals(2, doc.sections().size());
        assertEquals(2, doc.sections().get(0).level());
        assertEquals(1, doc.codeBlocks().size());
        assertEquals("java", doc.codeBlocks().get(0).language());
        assertEquals("System.out.println(\"ok\");", doc.codeBlocks().get(0).content());
    }

    @Test
    void handlesDocumentWithoutTitleOrCodeBlocks() {
        var doc = AsciiDocHeaderTocParser.parse("== Only Section\nSome text.");
        assertNull(doc.title());
        assertEquals(1, doc.sections().size());
        assertTrue(doc.codeBlocks().isEmpty());
    }

    @Test
    void rejectsNullInput() {
        assertThrows(NullPointerException.class, () -> AsciiDocHeaderTocParser.parse(null));
    }
}

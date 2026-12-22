package com.msp.fmt.rst;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RstDirectiveParserLiteTest {

    @Test
    void parsesSectionsAndDirectivesWithOptionsAndBody() {
        String rst = """
                Introduction
                ============

                .. code-block:: java
                   :linenos: true

                   int x = 42;

                .. note::
                   Remember to close resources.
                """;
        var parsed = RstDirectiveParserLite.parse(rst);
        assertEquals(1, parsed.sections().size());
        assertEquals("Introduction", parsed.sections().get(0).title());
        assertEquals(2, parsed.directives().size());
        assertEquals("code-block", parsed.directives().get(0).name());
        assertEquals("java", parsed.directives().get(0).argument());
        assertEquals("true", parsed.directives().get(0).options().get("linenos"));
        assertEquals("int x = 42;", parsed.directives().get(0).body());
        assertEquals("Remember to close resources.", parsed.directives().get(1).body());
    }

    @Test
    void returnsEmptyListsForPlainParagraph() {
        var parsed = RstDirectiveParserLite.parse("Just a normal paragraph without headings.");
        assertTrue(parsed.sections().isEmpty());
        assertTrue(parsed.directives().isEmpty());
    }

    @Test
    void rejectsNullInput() {
        assertThrows(NullPointerException.class, () -> RstDirectiveParserLite.parse(null));
    }
}

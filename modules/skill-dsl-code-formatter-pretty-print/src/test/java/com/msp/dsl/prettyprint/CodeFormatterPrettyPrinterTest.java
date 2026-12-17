package com.msp.dsl.prettyprint;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CodeFormatterPrettyPrinterTest {

    @Test
    void formatsNestedBraceBlocksWithConsistentIndentation() {
        String raw = "if(ok){int x=1;return x;}";
        String formatted = CodeFormatterPrettyPrinter.format(raw, 2);
        assertEquals("if(ok) {\n  int x=1;\n  return x;\n}", formatted);
    }

    @Test
    void preservesBracesAndSemicolonsInsideStringLiterals() {
        String raw = "print(\"{a;b}\");";
        assertEquals("print(\"{a;b}\");", CodeFormatterPrettyPrinter.format(raw, 2));
    }

    @Test
    void rejectsInvalidIndentSize() {
        assertThrows(IllegalArgumentException.class, () -> CodeFormatterPrettyPrinter.format("a;", 0));
    }
}

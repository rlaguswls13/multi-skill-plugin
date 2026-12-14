package com.msp.dsl.boolquery;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class BooleanSearchQueryAstTest {

    @Test
    void evaluatesAndOrNotAndParentheses() {
        var ast = BooleanSearchQueryAst.parse("(java OR kotlin) AND NOT legacy");
        assertTrue(ast.matches("Modern Java 21 backend", Map.of()));
        assertFalse(ast.matches("Legacy Java 8 app", Map.of()));
    }

    @Test
    void supportsQuotedPhrasesAndFieldFilters() {
        var ast = BooleanSearchQueryAst.parse("\"zero dependency\" AND author:kim");
        assertTrue(ast.matches("Pure zero dependency library", Map.of("author", "Kim")));
        assertFalse(ast.matches("Pure zero dependency library", Map.of("author", "Lee")));
    }

    @Test
    void rejectsMalformedQueries() {
        assertThrows(IllegalArgumentException.class, () -> BooleanSearchQueryAst.parse("\"unterminated"));
        assertThrows(IllegalArgumentException.class, () -> BooleanSearchQueryAst.parse("(java OR kotlin"));
    }
}

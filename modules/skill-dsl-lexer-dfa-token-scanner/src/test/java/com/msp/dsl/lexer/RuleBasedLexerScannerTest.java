package com.msp.dsl.lexer;

import com.msp.dsl.lexer.RuleBasedLexerScanner.TokenRule;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class RuleBasedLexerScannerTest {

    private static RuleBasedLexerScanner sampleLexer() {
        return new RuleBasedLexerScanner(List.of(
                new TokenRule("WS", "[ \\t\\r\\n]+", true),
                new TokenRule("KW_LET", "let\\b", false),
                new TokenRule("IDENT", "[a-zA-Z_][a-zA-Z0-9_]*", false),
                new TokenRule("NUM", "[0-9]+", false),
                new TokenRule("EQ", "=", false)
        ));
    }

    @Test
    void tokenizesWithLongestMatchAndLineColumnTracking() {
        var tokens = sampleLexer().tokenize("let x = 42\nlet_var = 7");
        assertEquals(7, tokens.size());
        assertEquals("KW_LET", tokens.get(0).type());
        assertEquals("IDENT", tokens.get(4).type());
        assertEquals("let_var", tokens.get(4).lexeme());
        assertEquals(2, tokens.get(4).line());
        assertEquals(1, tokens.get(4).column());
    }

    @Test
    void reportsUnexpectedCharacterWithPosition() {
        var ex = assertThrows(IllegalArgumentException.class, () -> sampleLexer().tokenize("let x = @"));
        assertTrue(ex.getMessage().contains("line 1, col 9"));
    }

    @Test
    void handlesEmptyInputCleanly() {
        assertTrue(sampleLexer().tokenize("   ").isEmpty());
    }
}

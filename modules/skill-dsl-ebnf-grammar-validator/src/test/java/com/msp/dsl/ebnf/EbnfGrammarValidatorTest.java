package com.msp.dsl.ebnf;

import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class EbnfGrammarValidatorTest {

    @Test
    void validatesWellFormedEbnfGrammar() {
        String ebnf = """
                (* arithmetic grammar *)
                expr = term , { "+" , term } ;
                term = digit , { digit } ;
                digit = "0" | "1" | "2" ;
                """;
        var rep = EbnfGrammarValidator.validate(ebnf);
        assertTrue(rep.valid());
        assertEquals(Set.of("expr", "term", "digit"), rep.definedRules());
        assertTrue(rep.undefinedSymbols().isEmpty());
        assertTrue(rep.unreachableRules().isEmpty());
        assertTrue(rep.leftRecursiveRules().isEmpty());
    }

    @Test
    void detectsUndefinedUnreachableAndLeftRecursiveRules() {
        String ebnf = """
                expr = expr , "+" , factor | missing_sym ;
                factor = "x" ;
                orphan = "y" ;
                """;
        var rep = EbnfGrammarValidator.validate(ebnf);
        assertFalse(rep.valid());
        assertEquals(Set.of("missing_sym"), rep.undefinedSymbols());
        assertEquals(Set.of("orphan"), rep.unreachableRules());
        assertEquals(Set.of("expr"), rep.leftRecursiveRules());
    }

    @Test
    void detectsUnbalancedBracketsAsSyntaxError() {
        var rep = EbnfGrammarValidator.validate("a = [ \"x\" ;");
        assertFalse(rep.valid());
        assertFalse(rep.syntaxErrors().isEmpty());
    }
}

package com.msp.dsl.peg;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class PegParserCombinatorTest {

    @Test
    void parsesLiteralRegexAndCharRangePrimitives() {
        PegParser<String> ident = Peg.regex("[A-Za-z_][A-Za-z0-9_]*");
        PegParser<Character> digit = Peg.charRange('0', '9');
        PegParser<List<Object>> assign = Peg.sequence(ident, Peg.literal("="), digit);

        ParseResult<List<Object>> res = assign.parseFull("x1=7");
        assertTrue(res.isSuccess());
        assertEquals(List.of("x1", "=", '7'), res.valueOrThrow());
    }

    @Test
    void enforcesPegOrderedChoicePriorityAndRepetitionCombinators() {
        PegParser<String> kw = Peg.orderedChoice(Peg.literal("elseif"), Peg.literal("else"), Peg.literal("if"));
        assertEquals("elseif", kw.parseFull("elseif").valueOrThrow());

        PegParser<List<Character>> digits = Peg.charRange('0', '9').oneOrMore();
        assertEquals(List.of('1', '2', '3'), digits.parseFull("123").valueOrThrow());
        assertTrue(digits.parseFull("").isFailure());

        PegParser<Optional<String>> optSign = Peg.literal("-").optional();
        assertEquals(Optional.of("-"), optSign.parse("-5").valueOrThrow());
        assertEquals(Optional.empty(), optSign.parse("5").valueOrThrow());
    }

    @Test
    void supportsPositiveAndNegativeLookaheadPredicatesWithoutConsumingInput() {
        // Match identifier only if NOT followed by '(' (e.g., variable, not function call)
        PegParser<String> varName = Peg.regex("[a-z]+").thenLeft(Peg.literal("(").notPredicate());
        assertEquals("foo", varName.parse("foo + 1").valueOrThrow());
        assertTrue(varName.parse("foo(1)").isFailure());

        // Positive lookahead: match 'a' only if followed by 'b', without consuming 'b'
        PegParser<String> aBeforeB = Peg.literal("a").thenLeft(Peg.literal("b").andPredicate());
        ParseResult<String> res = aBeforeB.parse("ab");
        assertTrue(res.isSuccess());
        assertEquals("a", res.valueOrThrow());
        assertEquals(1, ((ParseResult.Success<String>) res).nextPos());
    }

    @Test
    void evaluatesRecursiveArithmeticGrammarUsingLazyCombinator() {
        PegParser<String> ws = Peg.regex("\\s*");
        PegParser<Integer> number = ws.thenRight(Peg.regex("\\d+")).thenLeft(ws).map(Integer::parseInt);

        AtomicReference<PegParser<Integer>> exprRef = new AtomicReference<>();
        PegParser<Integer> exprLazy = Peg.lazy(exprRef::get);

        PegParser<Integer> factor = Peg.orderedChoice(
                ws.thenRight(Peg.literal("(")).thenRight(exprLazy).thenLeft(Peg.literal(")")).thenLeft(ws),
                number
        );

        PegParser<Integer> term = factor.thenCombine(
                ws.thenRight(Peg.literal("*")).thenRight(factor).zeroOrMore(),
                (first, rest) -> {
                    int acc = first;
                    for (int n : rest) acc *= n;
                    return acc;
                }
        );

        PegParser<Integer> expr = term.thenCombine(
                ws.thenRight(Peg.literal("+")).thenRight(term).zeroOrMore(),
                (first, rest) -> {
                    int acc = first;
                    for (int n : rest) acc += n;
                    return acc;
                }
        );
        exprRef.set(expr);

        assertEquals(14, expr.parseFull("2 + 3 * 4").valueOrThrow());
        assertEquals(20, expr.parseFull("(2 + 3) * 4").valueOrThrow());
        assertEquals(35, expr.parseFull("((1 + 2) * (3 + 4)) + 14").valueOrThrow());
    }

    @Test
    void guaranteesLinearTimeWithPackratMemoizationOnBacktrackingGrammar() {
        // Pathological backtracking grammar without memoization: S -> (S 'a' / 'a') '!' | ...
        // Here: P -> '(' P ')' 'x' / '(' P ')' 'y' — without packrat memoization, nested '('...' )' blows up 2^N!
        AtomicReference<PegParser<String>> pRef = new AtomicReference<>();
        PegParser<String> pLazy = Peg.lazy(pRef::get);

        PegParser<String> wrappedX = Peg.literal("(").thenRight(pLazy).thenLeft(Peg.literal(")")).thenLeft(Peg.literal("x"));
        PegParser<String> wrappedY = Peg.literal("(").thenRight(pLazy).thenLeft(Peg.literal(")")).thenLeft(Peg.literal("y"));
        PegParser<String> p = Peg.orderedChoice(wrappedX, wrappedY, Peg.literal("a"));
        pRef.set(p);

        int depth = 25; // 2^25 = 33,554,432 without memoization!
        StringBuilder input = new StringBuilder();
        for (int i = 0; i < depth; i++) input.append('(');
        input.append('a');
        for (int i = 0; i < depth; i++) input.append(")y");

        ParseContext ctx = new ParseContext(input.toString());
        ParseResult<String> res = p.parse(ctx);
        assertTrue(res.isSuccess());
        assertEquals(input.length(), ((ParseResult.Success<String>) res).nextPos());
        assertTrue(ctx.memoHits() >= depth, "Expected Packrat memoization hits >= " + depth + ", got " + ctx.memoHits());
    }

    @Test
    void reportsFailurePositionAndExpectedLabel() {
        PegParser<String> header = Peg.literal("HTTP/").named("HTTP version prefix");
        ParseResult<String> res = header.parseFull("FTP/1.0");
        assertTrue(res.isFailure());
        ParseResult.Failure<String> f = (ParseResult.Failure<String>) res;
        assertEquals(0, f.pos());
        assertEquals("HTTP version prefix", f.expected());
        assertThrows(IllegalStateException.class, res::valueOrThrow);
    }
}

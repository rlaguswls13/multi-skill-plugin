package com.msp.fmt.json5;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class Json5ParserTest {

    @Test
    void parsesCommentsTrailingCommasUnquotedKeysAndSingleQuotes() {
        String input = """
                {
                  // single-line comment
                  unquotedKey: 'single quoted value',
                  $dollar_1: "double quoted",
                  /* multi-line
                     comment */
                  nested: {
                    flag: true,
                    empty: null,
                  },
                }
                """;
        Map<String, Object> result = Json5Parser.parseObject(input);
        assertEquals("single quoted value", result.get("unquotedKey"));
        assertEquals("double quoted", result.get("$dollar_1"));
        assertEquals(Map.of("flag", true), filterNonNull((Map<?, ?>) result.get("nested")));
        assertTrue(((Map<?, ?>) result.get("nested")).containsKey("empty"));
        assertNull(((Map<?, ?>) result.get("nested")).get("empty"));
    }

    @Test
    void parsesHexNumbersLeadingAndTrailingDecimalsAndSpecialFloats() {
        String input = """
                {
                  hexUpper: 0xDEADBEEF,
                  hexNeg: -0x10,
                  leadingDot: .5,
                  negLeadingDot: -.25,
                  trailingDot: 5.,
                  plusInt: +42,
                  inf: Infinity,
                  negInf: -Infinity,
                  notANum: NaN,
                }
                """;
        Map<String, Object> result = Json5Parser.parseObject(input);
        assertEquals(0xDEADBEEFL, result.get("hexUpper"));
        assertEquals(-16L, result.get("hexNeg"));
        assertEquals(0.5, result.get("leadingDot"));
        assertEquals(-0.25, result.get("negLeadingDot"));
        assertEquals(5.0, result.get("trailingDot"));
        assertEquals(42L, result.get("plusInt"));
        assertEquals(Double.POSITIVE_INFINITY, result.get("inf"));
        assertEquals(Double.NEGATIVE_INFINITY, result.get("negInf"));
        assertTrue(Double.isNaN((Double) result.get("notANum")));
    }

    @Test
    void parsesArraysWithTrailingCommasAndInlineComments() {
        String input = """
                [
                  1, // first
                  'two', /* second */
                  [true, false,],
                ]
                """;
        List<Object> list = Json5Parser.parseArray(input);
        assertEquals(3, list.size());
        assertEquals(1L, list.get(0));
        assertEquals("two", list.get(1));
        assertEquals(List.of(true, false), list.get(2));
    }

    @Test
    void parsesStringEscapesAndLineContinuations() {
        String input = "'line1\\\nline2\\x41\\u0042\\'\\\"'";
        assertEquals("line1line2AB'\"", Json5Parser.parse(input));
    }

    @Test
    void rejectsUnterminatedCommentAndTrailingGarbage() {
        assertThrows(Json5ParseException.class, () -> Json5Parser.parse("{ a: 1 /* unclosed"));
        assertThrows(Json5ParseException.class, () -> Json5Parser.parse("{ a: 1 } extra"));
        assertThrows(Json5ParseException.class, () -> Json5Parser.parse(""));
    }

    @Test
    void rejectsMalformedNumbersAndDoubleCommas() {
        assertThrows(Json5ParseException.class, () -> Json5Parser.parse("0123"));
        assertThrows(Json5ParseException.class, () -> Json5Parser.parse("0x"));
        assertThrows(Json5ParseException.class, () -> Json5Parser.parse("[1,,2]"));
        assertThrows(Json5ParseException.class, () -> Json5Parser.parseObject("[1, 2]"));
    }

    @Test
    void enforcesMaxNestingDepth() {
        assertThrows(Json5ParseException.class, () -> Json5Parser.parse("[[[1]]]", 2));
        assertEquals(List.of(List.of(1L)), Json5Parser.parse("[[1]]", 2));
    }

    private static Map<Object, Object> filterNonNull(Map<?, ?> map) {
        Map<Object, Object> out = new java.util.LinkedHashMap<>();
        map.forEach((k, v) -> {
            if (v != null) {
                out.put(k, v);
            }
        });
        return out;
    }
}

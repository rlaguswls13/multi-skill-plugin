package com.msp.http.odata;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class ODataFilterParserTest {

    @Test
    void evaluatesNumericAndStringComparisons() {
        Map<String, Object> item = Map.of("price", 150, "category", "electronics", "active", true);
        assertTrue(ODataFilterParser.matches("price ge 100 and price lt 200", item));
        assertTrue(ODataFilterParser.matches("category eq 'electronics' and active eq true", item));
        assertFalse(ODataFilterParser.matches("category ne 'electronics'", item));
    }

    @Test
    void evaluatesPrecedenceParenthesesAndNot() {
        Map<String, Object> item = Map.of("tier", "FREE", "score", 95);
        assertTrue(ODataFilterParser.matches("tier eq 'VIP' or (tier eq 'FREE' and score gt 90)", item));
        assertTrue(ODataFilterParser.matches("not (tier eq 'VIP')", item));
        assertFalse(ODataFilterParser.matches("not (score ge 95)", item));
    }

    @Test
    void evaluatesStringFunctions() {
        Map<String, Object> user = Map.of("email", "alice@acme.co.kr", "name", "Alice Kim");
        assertTrue(ODataFilterParser.matches("contains(email, 'acme')", user));
        assertTrue(ODataFilterParser.matches("startswith(name, 'Alice')", user));
        assertTrue(ODataFilterParser.matches("endswith(email, '.kr')", user));
        assertFalse(ODataFilterParser.matches("endswith(email, '.jp')", user));
    }

    @Test
    void supportsEscapedSingleQuotesInStringLiterals() {
        Map<String, Object> item = Map.of("title", "O'Reilly Java");
        assertTrue(ODataFilterParser.matches("title eq 'O''Reilly Java'", item));
    }

    @Test
    void rejectsMalformedFilterExpressions() {
        assertThrows(IllegalArgumentException.class, () -> ODataFilterParser.parse("price gt 'unclosed"));
        assertThrows(IllegalArgumentException.class, () -> ODataFilterParser.parse("unknownFn(a, 'b')"));
        assertThrows(IllegalArgumentException.class, () -> ODataFilterParser.parse("price eq 10 trailing"));
    }
}

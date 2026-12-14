package com.msp.http.rsql;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class RsqlFiqlQueryParserTest {

    @Test
    void parsesAndEvaluatesAndOrWithParentheses() {
        var ast = RsqlFiqlQueryParser.parse("(status==ACTIVE,status==PENDING);amount=ge=100;region=in=(KR,US)");
        assertTrue(RsqlFiqlQueryParser.evaluate(ast, Map.of("status", "ACTIVE", "amount", 150, "region", "KR")));
        assertFalse(RsqlFiqlQueryParser.evaluate(ast, Map.of("status", "CANCELLED", "amount", 150, "region", "KR")));
        assertFalse(RsqlFiqlQueryParser.evaluate(ast, Map.of("status", "PENDING", "amount", 50, "region", "US")));
    }

    @Test
    void supportsWildcardsAndQuotedArguments() {
        var ast = RsqlFiqlQueryParser.parse("name==\"Kim*\";role!=GUEST");
        assertTrue(RsqlFiqlQueryParser.evaluate(ast, Map.of("name", "Kim Minsoo", "role", "ADMIN")));
        assertFalse(RsqlFiqlQueryParser.evaluate(ast, Map.of("name", "Lee", "role", "ADMIN")));
    }

    @Test
    void rejectsMalformedQueries() {
        assertThrows(IllegalArgumentException.class, () -> RsqlFiqlQueryParser.parse(""));
        assertThrows(IllegalArgumentException.class, () -> RsqlFiqlQueryParser.parse("(status==OK"));
        assertThrows(IllegalArgumentException.class, () -> RsqlFiqlQueryParser.parse("status~OK"));
    }
}

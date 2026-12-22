package com.msp.sql.tsquery;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class TsQuerySanitizerBuilderTest {

    @Test
    void sanitizesOperatorsAndBuildsPrefixAndQuery() {
        String q = TsQuerySanitizerBuilder.buildTsQuery(
                "java & (spring | !drop'table)", TsQuerySanitizerBuilder.JoinMode.AND, true);
        assertEquals("java:* & spring:* & droptable:*", q);
    }

    @Test
    void supportsOrAndPhraseModesAndKoreanTokens() {
        assertEquals("서울 | 부산", TsQuerySanitizerBuilder.buildTsQuery(
                "서울  부산", TsQuerySanitizerBuilder.JoinMode.OR, false));
        assertEquals("quick <-> brown <-> fox", TsQuerySanitizerBuilder.buildTsQuery(
                "quick brown fox", TsQuerySanitizerBuilder.JoinMode.PHRASE, false));
        assertEquals(List.of(), TsQuerySanitizerBuilder.sanitizeTokens("  !@#$%^&*()  "));
    }

    @Test
    void buildsSafeParameterizedPredicateAndRejectsInjectionIdentifier() {
        assertEquals("search_vec @@ to_tsquery('simple', ?)",
                TsQuerySanitizerBuilder.buildSqlPredicate("search_vec", "simple"));
        assertThrows(IllegalArgumentException.class,
                () -> TsQuerySanitizerBuilder.buildSqlPredicate("col; DROP TABLE x", "simple"));
    }
}

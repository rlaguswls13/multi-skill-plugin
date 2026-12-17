package com.msp.sql.fulltext;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class FulltextBooleanQueryBuilderTest {

    @Test
    void translatesToAllThreeFulltextEngines() {
        var b = new FulltextBooleanQueryBuilder()
                .must("java")
                .prefix("plug")
                .mustNot("legacy");

        assertEquals("java & plug:* & !legacy", b.build(FulltextBooleanQueryBuilder.Engine.POSTGRES_TSQUERY));
        assertEquals("+java +plug* -legacy", b.build(FulltextBooleanQueryBuilder.Engine.MYSQL_BOOLEAN));
        assertEquals("java AND plug* NOT legacy", b.build(FulltextBooleanQueryBuilder.Engine.SQLITE_FTS5));
    }

    @Test
    void stripsInjectionOperatorsFromUserTerms() {
        var b = new FulltextBooleanQueryBuilder().must("hello'; DROP TABLE --");
        assertEquals("helloDROPTABLE--", b.build(FulltextBooleanQueryBuilder.Engine.POSTGRES_TSQUERY));
    }

    @Test
    void rejectsEmptyBuilderOrSymbolOnlyTerms() {
        assertThrows(IllegalStateException.class,
                () -> new FulltextBooleanQueryBuilder().build(FulltextBooleanQueryBuilder.Engine.POSTGRES_TSQUERY));
        assertThrows(IllegalArgumentException.class,
                () -> new FulltextBooleanQueryBuilder().must("!!!"));
    }
}

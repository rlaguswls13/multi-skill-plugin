package com.msp.sql.nullsafe;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SqlNullSafePredicateBuilderTest {

    @Test
    void buildsPostgresMysqlAndSqliteNullSafePredicates() {
        assertEquals("a.col IS NOT DISTINCT FROM b.col",
                SqlNullSafePredicateBuilder.equalsNullSafe("a.col", "b.col", SqlNullSafePredicateBuilder.Dialect.ANSI_POSTGRES));
        assertEquals("a.col <=> b.col",
                SqlNullSafePredicateBuilder.equalsNullSafe("a.col", "b.col", SqlNullSafePredicateBuilder.Dialect.MYSQL));
        assertEquals("a.col IS b.col",
                SqlNullSafePredicateBuilder.equalsNullSafe("a.col", "b.col", SqlNullSafePredicateBuilder.Dialect.SQLITE));
    }

    @Test
    void buildsNotEqualsNullSafeAcrossDialects() {
        assertEquals("a.col IS DISTINCT FROM ?",
                SqlNullSafePredicateBuilder.notEqualsNullSafe("a.col", "?", SqlNullSafePredicateBuilder.Dialect.ANSI_POSTGRES));
        assertEquals("NOT (a.col <=> ?)",
                SqlNullSafePredicateBuilder.notEqualsNullSafe("a.col", "?", SqlNullSafePredicateBuilder.Dialect.MYSQL));
        assertEquals("a.col IS NOT ?",
                SqlNullSafePredicateBuilder.notEqualsNullSafe("a.col", "?", SqlNullSafePredicateBuilder.Dialect.SQLITE));
    }

    @Test
    void buildsOracleFallbackExpression() {
        String expr = SqlNullSafePredicateBuilder.equalsNullSafe("x", "y", SqlNullSafePredicateBuilder.Dialect.ORACLE_FALLBACK);
        assertTrue(expr.contains("x IS NULL AND y IS NULL"));
    }
}

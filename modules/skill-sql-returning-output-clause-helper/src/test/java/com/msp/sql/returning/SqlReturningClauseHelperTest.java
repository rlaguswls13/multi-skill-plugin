package com.msp.sql.returning;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SqlReturningClauseHelperTest {

    @Test
    void buildsPostgresAndMssqlReturningClauses() {
        String pg = SqlReturningClauseHelper.insertWithReturning(
                SqlReturningClauseHelper.Dialect.POSTGRESQL, "orders", List.of("user_id", "amount"), List.of("id"));
        assertEquals("INSERT INTO orders (user_id, amount) VALUES (?, ?) RETURNING id", pg);

        String mssql = SqlReturningClauseHelper.insertWithReturning(
                SqlReturningClauseHelper.Dialect.MSSQL, "orders", List.of("user_id"), List.of("id", "created_at"));
        assertEquals("INSERT INTO orders (user_id) OUTPUT INSERTED.id, INSERTED.created_at VALUES (?)", mssql);
    }

    @Test
    void buildsOracleReturningIntoClause() {
        String ora = SqlReturningClauseHelper.updateReturningSuffix(
                SqlReturningClauseHelper.Dialect.ORACLE, List.of("id"));
        assertEquals("RETURNING id INTO :out_id", ora);
    }

    @Test
    void rejectsSqlInjectionIdentifiers() {
        assertThrows(IllegalArgumentException.class, () ->
                SqlReturningClauseHelper.insertWithReturning(
                        SqlReturningClauseHelper.Dialect.POSTGRESQL, "orders; DROP TABLE x", List.of("a"), List.of("id")));
    }
}

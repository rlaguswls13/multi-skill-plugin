package com.msp.sql.paging;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SqlPaginationRewriterTest {

    @Test
    void rewritesMysqlAndPostgresLimitOffset() {
        String sql = "SELECT id, name FROM users WHERE active = true ORDER BY id DESC;";
        String mysql = SqlPaginationRewriter.rewrite(sql, SqlDialect.MYSQL, 20, 40);
        String pg = SqlPaginationRewriter.rewrite(sql, SqlDialect.POSTGRES, 20, 40);

        String expected = "SELECT id, name FROM users WHERE active = true ORDER BY id DESC LIMIT 20 OFFSET 40";
        assertEquals(expected, mysql);
        assertEquals(expected, pg);
    }

    @Test
    void rewritesAnsiAndOracle12cFetchNext() {
        String sql = "SELECT id, email FROM accounts ORDER BY created_at DESC";
        String ansi = SqlPaginationRewriter.rewrite(sql, SqlDialect.ANSI, 10, 0);
        String oracle = SqlPaginationRewriter.rewrite(sql, SqlDialect.ORACLE_12C, 10, 30);

        assertEquals(
                "SELECT id, email FROM accounts ORDER BY created_at DESC OFFSET 0 ROWS FETCH NEXT 10 ROWS ONLY",
                ansi);
        assertEquals(
                "SELECT id, email FROM accounts ORDER BY created_at DESC OFFSET 30 ROWS FETCH NEXT 10 ROWS ONLY",
                oracle);
    }

    @Test
    void mssqlEnforcesTopLevelOrderByGuardAndSupportsAutoFallback() {
        String withoutOrderBy = "SELECT id, ROW_NUMBER() OVER (ORDER BY id) AS rn FROM orders";
        assertFalse(SqlPaginationRewriter.hasTopLevelOrderBy(withoutOrderBy));

        IllegalArgumentException ex = assertThrows(
                IllegalArgumentException.class,
                () -> SqlPaginationRewriter.rewrite(withoutOrderBy, SqlDialect.MSSQL, 25, 50));
        assertTrue(ex.getMessage().contains("ORDER BY"));

        String withAutoFallback = SqlPaginationRewriter.rewrite(withoutOrderBy, SqlDialect.MSSQL, 25, 50, true);
        assertEquals(
                "SELECT id, ROW_NUMBER() OVER (ORDER BY id) AS rn FROM orders ORDER BY (SELECT NULL) OFFSET 50 ROWS FETCH NEXT 25 ROWS ONLY",
                withAutoFallback);

        String withTopLevelOrderBy = "SELECT id FROM orders ORDER BY id ASC";
        assertTrue(SqlPaginationRewriter.hasTopLevelOrderBy(withTopLevelOrderBy));
        assertEquals(
                "SELECT id FROM orders ORDER BY id ASC OFFSET 50 ROWS FETCH NEXT 25 ROWS ONLY",
                SqlPaginationRewriter.rewrite(withTopLevelOrderBy, SqlDialect.MSSQL, 25, 50));
    }

    @Test
    void rewriteParameterizedReturnsDialectSpecificBindOrder() {
        String sql = "WITH active_users AS (SELECT id FROM users WHERE active = 1) SELECT id FROM active_users ORDER BY id";

        PagedQuery pgQuery = SqlPaginationRewriter.rewriteParameterized(sql, SqlDialect.POSTGRES, 15, 30);
        assertEquals(sql + " LIMIT ? OFFSET ?", pgQuery.sql());
        assertEquals(List.of(15L, 30L), pgQuery.parameters());

        PagedQuery oracleQuery = SqlPaginationRewriter.rewriteParameterized(sql, SqlDialect.ORACLE_12C, 15, 30);
        assertEquals(sql + " OFFSET ? ROWS FETCH NEXT ? ROWS ONLY", oracleQuery.sql());
        assertEquals(List.of(30L, 15L), oracleQuery.parameters());
    }

    @Test
    void ignoresOrderByInsideCommentsAndStringLiterals() {
        String sql = "SELECT 'ORDER BY fake' AS label /* ORDER BY ignored */ FROM items -- ORDER BY ignored\nWHERE status = 'OPEN'";
        assertFalse(SqlPaginationRewriter.hasTopLevelOrderBy(sql));
        assertThrows(IllegalArgumentException.class,
                () -> SqlPaginationRewriter.rewrite(sql, SqlDialect.MSSQL, 10, 0));
    }

    @Test
    void rejectsNonSelectQueriesInvalidBoundsAndExistingPagination() {
        assertThrows(IllegalArgumentException.class,
                () -> SqlPaginationRewriter.rewrite("DELETE FROM users WHERE id = 1", SqlDialect.MYSQL, 10, 0));
        assertThrows(IllegalArgumentException.class,
                () -> SqlPaginationRewriter.rewrite("SELECT * FROM users", SqlDialect.MYSQL, 0, 0));
        assertThrows(IllegalArgumentException.class,
                () -> SqlPaginationRewriter.rewrite("SELECT * FROM users", SqlDialect.MYSQL, 10, -1));
        assertThrows(IllegalArgumentException.class,
                () -> SqlPaginationRewriter.rewrite("SELECT * FROM users LIMIT 5", SqlDialect.MYSQL, 10, 0));
        assertThrows(IllegalArgumentException.class,
                () -> SqlPaginationRewriter.rewrite("   ", SqlDialect.POSTGRES, 10, 0));
    }
}

package com.msp.sql.softdelete;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SqlSoftDeleteFilterInjectorTest {

    @Test
    void injectsWhereBeforeOrderByGroupByAndLimit() {
        String sql = "SELECT id, name FROM users ORDER BY created_at DESC LIMIT 20";
        assertEquals(
                "SELECT id, name FROM users WHERE deleted_at IS NULL ORDER BY created_at DESC LIMIT 20",
                SqlSoftDeleteFilterInjector.inject(sql));

        String grouped = "SELECT dept_id, COUNT(*) FROM employees GROUP BY dept_id HAVING COUNT(*) > 5";
        assertEquals(
                "SELECT dept_id, COUNT(*) FROM employees WHERE deleted_at IS NULL GROUP BY dept_id HAVING COUNT(*) > 5",
                SqlSoftDeleteFilterInjector.inject(grouped));
    }

    @Test
    void appendsToExistingWhereAndWrapsOrConditionsInParentheses() {
        String simple = "SELECT * FROM orders WHERE status = 'PAID' ORDER BY id DESC";
        assertEquals(
                "SELECT * FROM orders WHERE status = 'PAID' AND deleted_at IS NULL ORDER BY id DESC",
                SqlSoftDeleteFilterInjector.inject(simple));

        String withOr = "SELECT * FROM orders WHERE status = 'PAID' OR status = 'SHIPPED' LIMIT 10";
        assertEquals(
                "SELECT * FROM orders WHERE (status = 'PAID' OR status = 'SHIPPED') AND deleted_at IS NULL LIMIT 10",
                SqlSoftDeleteFilterInjector.inject(withOr));
    }

    @Test
    void supportsTableAliasesCustomColumnsAndUpdateStatements() {
        String aliased = "SELECT u.id, o.total FROM users u JOIN orders o ON u.id = o.user_id WHERE o.total > 100";
        assertEquals(
                "SELECT u.id, o.total FROM users u JOIN orders o ON u.id = o.user_id WHERE o.total > 100 AND u.deleted_at IS NULL",
                SqlSoftDeleteFilterInjector.inject(aliased, "u"));

        String update = "UPDATE accounts SET status = 'LOCKED' WHERE id = ?";
        assertEquals(
                "UPDATE accounts SET status = 'LOCKED' WHERE id = ? AND removed_at IS NULL",
                SqlSoftDeleteFilterInjector.inject(update, null, "removed_at"));
    }

    @Test
    void isIdempotentWhenSoftDeleteFilterAlreadyPresent() {
        String alreadyFiltered = "SELECT id FROM users WHERE status = 'ACTIVE' AND deleted_at IS NULL ORDER BY id";
        assertEquals(alreadyFiltered, SqlSoftDeleteFilterInjector.inject(alreadyFiltered));
        assertTrue(SqlSoftDeleteFilterInjector.hasSoftDeleteFilter(alreadyFiltered, "deleted_at"));
    }

    @Test
    void ignoresClausesInsideSubqueriesAndStringLiterals() {
        String subquery = "SELECT id FROM users WHERE id IN (SELECT user_id FROM logins WHERE note = 'ORDER BY x' ORDER BY id LIMIT 5)";
        assertEquals(
                subquery + " AND deleted_at IS NULL",
                SqlSoftDeleteFilterInjector.inject(subquery));
    }

    @Test
    void rejectsUnsupportedStatementsAndInvalidIdentifiers() {
        assertThrows(IllegalArgumentException.class,
                () -> SqlSoftDeleteFilterInjector.inject("DELETE FROM users WHERE id = 1"));
        assertThrows(IllegalArgumentException.class,
                () -> SqlSoftDeleteFilterInjector.inject("INSERT INTO users (id) VALUES (1)"));
        assertThrows(IllegalArgumentException.class,
                () -> SqlSoftDeleteFilterInjector.inject("SELECT * FROM users", "u; DROP TABLE users"));
        assertThrows(IllegalArgumentException.class,
                () -> SqlSoftDeleteFilterInjector.inject("   "));
    }
}

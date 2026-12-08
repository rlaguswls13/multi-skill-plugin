package com.msp.sql.tenantguard;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SqlTenantGuardTest {

    @Test
    void injectsTenantPredicateIntoSelectUpdateAndDelete() {
        TenantGuardedQuery select = SqlTenantGuard.inject("SELECT id, name FROM projects ORDER BY id DESC LIMIT 10");
        assertEquals("SELECT id, name FROM projects WHERE tenant_id = ? ORDER BY id DESC LIMIT 10", select.sql());
        assertTrue(select.injected());
        assertEquals(1, select.tenantBindIndex());

        TenantGuardedQuery update = SqlTenantGuard.inject("UPDATE invoices SET status = ? WHERE id = ?");
        assertEquals("UPDATE invoices SET status = ? WHERE id = ? AND tenant_id = ?", update.sql());
        assertTrue(update.injected());
        assertEquals(3, update.tenantBindIndex());

        TenantGuardedQuery delete = SqlTenantGuard.inject("DELETE FROM sessions WHERE expired_at < ?");
        assertEquals("DELETE FROM sessions WHERE expired_at < ? AND tenant_id = ?", delete.sql());
        assertTrue(delete.injected());
        assertEquals(2, delete.tenantBindIndex());
    }

    @Test
    void wrapsTopLevelOrInParenthesesToPreventTenantEscape() {
        TenantGuardedQuery guarded = SqlTenantGuard.inject(
                "SELECT * FROM tickets WHERE status = ? OR priority = ? ORDER BY id");

        assertEquals(
                "SELECT * FROM tickets WHERE (status = ? OR priority = ?) AND tenant_id = ? ORDER BY id",
                guarded.sql());
        assertEquals(3, guarded.tenantBindIndex());
        assertDoesNotThrow(() -> SqlTenantGuard.verifyTenantIsolated(guarded.sql()));
    }

    @Test
    void supportsTableAliasAndCustomTenantColumn() {
        TenantGuardedQuery guarded = SqlTenantGuard.inject(
                "SELECT o.id FROM orders o WHERE o.total > ?", "o", "org_id");

        assertEquals("SELECT o.id FROM orders o WHERE o.total > ? AND o.org_id = ?", guarded.sql());
        assertEquals(2, guarded.tenantBindIndex());
        assertEquals("o.org_id", guarded.tenantColumn());
        assertTrue(SqlTenantGuard.hasTenantPredicate(guarded.sql(), "org_id"));
    }

    @Test
    void skipsInjectionWhenQueryAlreadySafelyTenantIsolated() {
        String existing = "SELECT * FROM orders WHERE tenant_id = ? AND status = ?";
        TenantGuardedQuery result = SqlTenantGuard.inject(existing);

        assertEquals(existing, result.sql());
        assertFalse(result.injected());
        assertEquals(-1, result.tenantBindIndex());
    }

    @Test
    void verifierRejectsMissingOrOrWeakenedTenantPredicate() {
        assertThrows(TenantIsolationException.class,
                () -> SqlTenantGuard.verifyTenantIsolated("SELECT * FROM orders WHERE id = ?"));
        assertThrows(TenantIsolationException.class,
                () -> SqlTenantGuard.verifyTenantIsolated("DELETE FROM orders"));
        // Top-level OR bypasses tenant isolation!
        assertThrows(TenantIsolationException.class,
                () -> SqlTenantGuard.verifyTenantIsolated("SELECT * FROM orders WHERE tenant_id = ? OR status = 'PUBLIC'"));
        // Properly isolated query passes
        assertDoesNotThrow(
                () -> SqlTenantGuard.verifyTenantIsolated("SELECT * FROM orders WHERE tenant_id = ? AND status = 'PAID'"));
    }

    @Test
    void rejectsUnsupportedStatementsAndInvalidIdentifiers() {
        assertThrows(IllegalArgumentException.class,
                () -> SqlTenantGuard.inject("INSERT INTO orders (id) VALUES (?)"));
        assertThrows(IllegalArgumentException.class,
                () -> SqlTenantGuard.inject("SELECT * FROM orders", "o; DROP TABLE orders"));
        assertThrows(IllegalArgumentException.class,
                () -> SqlTenantGuard.inject("   "));
    }
}

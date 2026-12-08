package com.msp.sql.tenantguard;

import java.util.Objects;

/**
 * Result of injecting a multi-tenant predicate into a SQL statement.
 *
 * @param sql             resulting SQL statement with guaranteed tenant isolation
 * @param injected        {@code true} if a new {@code tenant_id = ?} predicate was injected,
 *                        {@code false} if a valid top-level tenant predicate was already present
 * @param tenantBindIndex 1-based JDBC {@code ?} bind parameter index of the injected tenant parameter,
 *                        or {@code -1} when {@code injected == false}
 * @param tenantColumn    qualified or unqualified tenant column name used in the predicate
 */
public record TenantGuardedQuery(
        String sql,
        boolean injected,
        int tenantBindIndex,
        String tenantColumn
) {
    public TenantGuardedQuery {
        Objects.requireNonNull(sql, "sql must not be null");
        Objects.requireNonNull(tenantColumn, "tenantColumn must not be null");
    }
}

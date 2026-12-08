package com.msp.sql.tenantguard;

/**
 * Thrown when a SQL statement fails multi-tenant isolation verification
 * (e.g., missing top-level {@code tenant_id = ?} predicate or weakened by a top-level {@code OR}).
 */
public class TenantIsolationException extends RuntimeException {

    public TenantIsolationException(String message) {
        super(message);
    }
}

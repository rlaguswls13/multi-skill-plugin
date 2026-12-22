package com.msp.sql.audittrigger;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AuditTriggerDdlGeneratorTest {

    @Test
    void generatesPostgresTriggerFunctionAndTrigger() {
        String ddl = AuditTriggerDdlGenerator.generate("orders", "orders_audit", "id", AuditTriggerDdlGenerator.Dialect.POSTGRESQL);
        assertTrue(ddl.contains("CREATE OR REPLACE FUNCTION fn_audit_orders()"));
        assertTrue(ddl.contains("to_jsonb(NEW)"));
        assertTrue(ddl.contains("CREATE TRIGGER trg_audit_orders AFTER INSERT OR UPDATE OR DELETE ON orders"));
    }

    @Test
    void generatesMysqlAndOracleTriggers() {
        String mysql = AuditTriggerDdlGenerator.generate("users", "users_audit", "user_id", AuditTriggerDdlGenerator.Dialect.MYSQL);
        assertTrue(mysql.contains("trg_audit_users_insert"));
        assertTrue(mysql.contains("trg_audit_users_delete"));

        String oracle = AuditTriggerDdlGenerator.generate("users", "users_audit", "user_id", AuditTriggerDdlGenerator.Dialect.ORACLE);
        assertTrue(oracle.contains("IF INSERTING THEN"));
        assertTrue(oracle.contains(":OLD.user_id"));
    }

    @Test
    void rejectsUnsafeSqlIdentifiers() {
        assertThrows(IllegalArgumentException.class,
                () -> AuditTriggerDdlGenerator.generate("orders; DROP TABLE x", "audit", "id", AuditTriggerDdlGenerator.Dialect.POSTGRESQL));
    }
}

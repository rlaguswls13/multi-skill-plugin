package com.msp.sql.audittrigger;

import java.util.List;
import java.util.Objects;

/**
 * Generates dialect-specific SQL audit trigger DDL ({@code POSTGRESQL}, {@code MYSQL}, {@code ORACLE})
 * to capture {@code INSERT}, {@code UPDATE}, and {@code DELETE} mutations into an audit log table.
 */
public final class AuditTriggerDdlGenerator {

    public enum Dialect { POSTGRESQL, MYSQL, ORACLE }

    private AuditTriggerDdlGenerator() {}

    public static String generate(String sourceTable, String auditTable, String primaryKeyColumn, Dialect dialect) {
        validateIdentifier(sourceTable);
        validateIdentifier(auditTable);
        validateIdentifier(primaryKeyColumn);
        Objects.requireNonNull(dialect, "dialect cannot be null");

        return switch (dialect) {
            case POSTGRESQL -> generatePostgres(sourceTable, auditTable, primaryKeyColumn);
            case MYSQL -> generateMysql(sourceTable, auditTable, primaryKeyColumn);
            case ORACLE -> generateOracle(sourceTable, auditTable, primaryKeyColumn);
        };
    }

    private static String generatePostgres(String src, String audit, String pk) {
        String fn = "fn_audit_" + src;
        String trg = "trg_audit_" + src;
        return "CREATE OR REPLACE FUNCTION " + fn + "() RETURNS TRIGGER AS $$\n"
                + "BEGIN\n"
                + "  IF TG_OP = 'DELETE' THEN\n"
                + "    INSERT INTO " + audit + " (entity_id, op, changed_at, old_row) VALUES (OLD." + pk + ", 'DELETE', NOW(), to_jsonb(OLD));\n"
                + "    RETURN OLD;\n"
                + "  ELSIF TG_OP = 'UPDATE' THEN\n"
                + "    INSERT INTO " + audit + " (entity_id, op, changed_at, old_row, new_row) VALUES (NEW." + pk + ", 'UPDATE', NOW(), to_jsonb(OLD), to_jsonb(NEW));\n"
                + "    RETURN NEW;\n"
                + "  ELSE\n"
                + "    INSERT INTO " + audit + " (entity_id, op, changed_at, new_row) VALUES (NEW." + pk + ", 'INSERT', NOW(), to_jsonb(NEW));\n"
                + "    RETURN NEW;\n"
                + "  END IF;\n"
                + "END;\n"
                + "$$ LANGUAGE plpgsql;\n"
                + "CREATE TRIGGER " + trg + " AFTER INSERT OR UPDATE OR DELETE ON " + src
                + " FOR EACH ROW EXECUTE FUNCTION " + fn + "();";
    }

    private static String generateMysql(String src, String audit, String pk) {
        StringBuilder sb = new StringBuilder();
        for (String op : List.of("INSERT", "UPDATE", "DELETE")) {
            String rowRef = "DELETE".equals(op) ? "OLD" : "NEW";
            sb.append("CREATE TRIGGER trg_audit_").append(src).append("_").append(op.toLowerCase())
                    .append(" AFTER ").append(op).append(" ON ").append(src)
                    .append(" FOR EACH ROW INSERT INTO ").append(audit)
                    .append(" (entity_id, op, changed_at) VALUES (").append(rowRef).append('.').append(pk)
                    .append(", '").append(op).append("', NOW());\n");
        }
        return sb.toString().trim();
    }

    private static String generateOracle(String src, String audit, String pk) {
        return "CREATE OR REPLACE TRIGGER trg_audit_" + src + "\n"
                + "AFTER INSERT OR UPDATE OR DELETE ON " + src + "\n"
                + "FOR EACH ROW\n"
                + "BEGIN\n"
                + "  IF INSERTING THEN\n"
                + "    INSERT INTO " + audit + " (entity_id, op, changed_at) VALUES (:NEW." + pk + ", 'INSERT', SYSTIMESTAMP);\n"
                + "  ELSIF UPDATING THEN\n"
                + "    INSERT INTO " + audit + " (entity_id, op, changed_at) VALUES (:NEW." + pk + ", 'UPDATE', SYSTIMESTAMP);\n"
                + "  ELSIF DELETING THEN\n"
                + "    INSERT INTO " + audit + " (entity_id, op, changed_at) VALUES (:OLD." + pk + ", 'DELETE', SYSTIMESTAMP);\n"
                + "  END IF;\n"
                + "END;";
    }

    private static void validateIdentifier(String id) {
        if (id == null || !id.matches("[A-Za-z_][A-Za-z0-9_]*")) {
            throw new IllegalArgumentException("Invalid SQL identifier: " + id);
        }
    }
}

package com.msp.sql.ddldiff;

/**
 * Target SQL dialect for generated DDL migration statements.
 */
public enum DdlDialect {
    POSTGRES,
    MYSQL;

    public String quoteIdentifier(String identifier) {
        if (this == MYSQL) {
            return "`" + identifier.replace("`", "``") + "`";
        }
        return "\"" + identifier.replace("\"", "\"\"") + "\"";
    }
}

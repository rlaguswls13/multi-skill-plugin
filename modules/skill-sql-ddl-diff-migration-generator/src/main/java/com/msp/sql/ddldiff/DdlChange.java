package com.msp.sql.ddldiff;

import java.util.Objects;

/**
 * Represents a single generated DDL statement and its metadata.
 */
public record DdlChange(
        ChangeType changeType,
        String tableName,
        String objectName,
        String ddl
) {
    public DdlChange {
        Objects.requireNonNull(changeType, "changeType must not be null");
        if (tableName == null || tableName.isBlank()) {
            throw new IllegalArgumentException("tableName must not be blank");
        }
        if (objectName == null || objectName.isBlank()) {
            throw new IllegalArgumentException("objectName must not be blank");
        }
        if (ddl == null || ddl.isBlank()) {
            throw new IllegalArgumentException("ddl must not be blank");
        }
    }
}

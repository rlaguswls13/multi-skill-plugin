package com.msp.sql.ddldiff;

/**
 * Category of a single DDL migration operation.
 */
public enum ChangeType {
    CREATE_TABLE(false),
    DROP_TABLE(true),
    ADD_COLUMN(false),
    DROP_COLUMN(true),
    ALTER_COLUMN_TYPE(false),
    ALTER_COLUMN_NULLABILITY(false),
    ALTER_COLUMN_DEFAULT(false),
    MODIFY_COLUMN(false),
    ADD_CONSTRAINT(false),
    DROP_CONSTRAINT(true),
    CREATE_INDEX(false),
    DROP_INDEX(true);

    private final boolean destructive;

    ChangeType(boolean destructive) {
        this.destructive = destructive;
    }

    public boolean isDestructive() {
        return destructive;
    }
}

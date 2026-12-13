package com.msp.sql.ddldiff;

/**
 * Supported table constraint types for DDL diffing.
 */
public enum ConstraintType {
    PRIMARY_KEY,
    UNIQUE,
    FOREIGN_KEY,
    CHECK
}

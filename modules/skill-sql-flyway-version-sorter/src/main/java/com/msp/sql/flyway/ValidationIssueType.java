package com.msp.sql.flyway;

/**
 * Classification of Flyway migration naming and ordering validation issues.
 */
public enum ValidationIssueType {
    INVALID_FILENAME,
    DUPLICATE_VERSION,
    DUPLICATE_REPEATABLE_DESCRIPTION,
    VERSION_GAP,
    ORPHAN_UNDO
}

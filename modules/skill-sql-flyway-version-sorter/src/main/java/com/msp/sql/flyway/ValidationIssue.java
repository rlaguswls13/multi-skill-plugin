package com.msp.sql.flyway;

import java.util.Objects;

/**
 * Single validation issue detected while analyzing a set of Flyway migration files.
 */
public record ValidationIssue(
        ValidationIssueType type,
        String fileName,
        String message
) {
    public ValidationIssue {
        Objects.requireNonNull(type, "type must not be null");
        if (fileName == null || fileName.isBlank()) {
            throw new IllegalArgumentException("fileName must not be blank");
        }
        if (message == null || message.isBlank()) {
            throw new IllegalArgumentException("message must not be blank");
        }
    }
}

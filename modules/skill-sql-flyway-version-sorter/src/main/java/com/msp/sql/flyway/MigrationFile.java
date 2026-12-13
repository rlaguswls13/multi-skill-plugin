package com.msp.sql.flyway;

import java.util.Objects;

/**
 * Parsed Flyway-style SQL migration file descriptor.
 */
public record MigrationFile(
        String fileName,
        MigrationType type,
        MigrationVersion version,
        String description
) {
    public MigrationFile {
        if (fileName == null || fileName.isBlank()) {
            throw new IllegalArgumentException("fileName must not be blank");
        }
        Objects.requireNonNull(type, "type must not be null");
        if (type == MigrationType.REPEATABLE && version != null) {
            throw new IllegalArgumentException("Repeatable migration must not have a version: " + fileName);
        }
        if (type != MigrationType.REPEATABLE && version == null) {
            throw new IllegalArgumentException(type + " migration requires a version: " + fileName);
        }
        if (description == null || description.isBlank()) {
            throw new IllegalArgumentException("Migration description must not be blank: " + fileName);
        }
    }
}

package com.msp.sql.flyway;

import java.util.List;

/**
 * Combined result of sorting and validating Flyway migration filenames.
 */
public record MigrationValidationReport(
        List<MigrationFile> sortedFiles,
        List<ValidationIssue> issues
) {
    public MigrationValidationReport {
        sortedFiles = sortedFiles == null ? List.of() : List.copyOf(sortedFiles);
        issues = issues == null ? List.of() : List.copyOf(issues);
    }

    public boolean isValid() {
        return issues.isEmpty();
    }

    public List<MigrationFile> versionedFiles() {
        return sortedFiles.stream().filter(f -> f.type() == MigrationType.VERSIONED).toList();
    }

    public List<MigrationFile> repeatableFiles() {
        return sortedFiles.stream().filter(f -> f.type() == MigrationType.REPEATABLE).toList();
    }

    public List<MigrationFile> undoFiles() {
        return sortedFiles.stream().filter(f -> f.type() == MigrationType.UNDO).toList();
    }
}

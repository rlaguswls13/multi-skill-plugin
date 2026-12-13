package com.msp.sql.ddldiff;

import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * Ordered list of DDL changes required to migrate from a source snapshot to a target snapshot.
 */
public record MigrationPlan(
        DdlDialect dialect,
        List<DdlChange> changes
) {
    public MigrationPlan {
        Objects.requireNonNull(dialect, "dialect must not be null");
        changes = changes == null ? List.of() : List.copyOf(changes);
    }

    public boolean isEmpty() {
        return changes.isEmpty();
    }

    public boolean hasDestructiveChanges() {
        return changes.stream().anyMatch(c -> c.changeType().isDestructive());
    }

    public List<String> statements() {
        return changes.stream().map(DdlChange::ddl).toList();
    }

    public String toSqlScript() {
        return changes.stream()
                .map(DdlChange::ddl)
                .collect(Collectors.joining("\n"));
    }
}

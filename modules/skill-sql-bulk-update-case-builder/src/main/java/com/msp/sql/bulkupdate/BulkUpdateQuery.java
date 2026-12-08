package com.msp.sql.bulkupdate;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Immutable result of {@link SqlBulkUpdateCaseBuilder} containing the generated parameterized
 * {@code UPDATE ... SET col = CASE id WHEN ? THEN ? ... END WHERE id IN (?, ...)} SQL
 * and its ordered bind parameters (preserving {@code null} values safely).
 */
public record BulkUpdateQuery(
        String sql,
        List<Object> parameters,
        int rowCount,
        List<String> updatedColumns
) {
    public BulkUpdateQuery {
        Objects.requireNonNull(sql, "sql must not be null");
        Objects.requireNonNull(parameters, "parameters must not be null");
        Objects.requireNonNull(updatedColumns, "updatedColumns must not be null");
        parameters = Collections.unmodifiableList(new ArrayList<>(parameters));
        updatedColumns = List.copyOf(updatedColumns);
    }

    public int parameterCount() {
        return parameters.size();
    }
}

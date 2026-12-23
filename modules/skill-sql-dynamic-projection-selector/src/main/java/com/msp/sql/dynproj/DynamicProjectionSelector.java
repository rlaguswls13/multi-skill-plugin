package com.msp.sql.dynproj;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Maps client-requested DTO field names through an explicit server-side allowlist into a
 * SQL-injection-safe {@code SELECT} projection list.
 */
public final class DynamicProjectionSelector {

    private final Map<String, String> fieldToColumn;
    private final List<String> defaultFields;

    public DynamicProjectionSelector(Map<String, String> fieldToColumn, List<String> defaultFields) {
        Objects.requireNonNull(fieldToColumn, "fieldToColumn must not be null");
        Objects.requireNonNull(defaultFields, "defaultFields must not be null");
        Map<String, String> validated = new LinkedHashMap<>();
        for (var e : fieldToColumn.entrySet()) {
            if (!e.getKey().matches("[A-Za-z_][A-Za-z0-9_]*")
                    || !e.getValue().matches("[A-Za-z_][A-Za-z0-9_.]*")) {
                throw new IllegalArgumentException("Invalid field or column identifier: " + e);
            }
            validated.put(e.getKey(), e.getValue());
        }
        this.fieldToColumn = Map.copyOf(validated);
        this.defaultFields = List.copyOf(defaultFields);
    }

    public String buildSelectClause(Collection<String> requestedFields, boolean strictMode) {
        Collection<String> effective = (requestedFields == null || requestedFields.isEmpty())
                ? defaultFields : requestedFields;
        List<String> parts = new ArrayList<>();
        for (String field : effective) {
            String col = fieldToColumn.get(field);
            if (col == null) {
                if (strictMode) {
                    throw new IllegalArgumentException("Disallowed projection field: " + field);
                }
                continue;
            }
            parts.add(col.equals(field) ? col : col + " AS " + field);
        }
        if (parts.isEmpty()) {
            throw new IllegalArgumentException("No valid projection fields resolved");
        }
        return String.join(", ", parts);
    }
}

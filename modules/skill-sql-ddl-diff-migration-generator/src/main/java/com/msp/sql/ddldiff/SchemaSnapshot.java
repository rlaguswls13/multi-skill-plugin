package com.msp.sql.ddldiff;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Immutable collection of {@link TableSnapshot}s representing a database schema state.
 */
public record SchemaSnapshot(List<TableSnapshot> tables) {

    public SchemaSnapshot {
        tables = tables == null ? List.of() : List.copyOf(tables);
    }

    public static SchemaSnapshot of(TableSnapshot... tables) {
        return new SchemaSnapshot(List.of(tables));
    }

    public Map<String, TableSnapshot> tableMap() {
        Map<String, TableSnapshot> map = new LinkedHashMap<>();
        for (TableSnapshot table : tables) {
            map.put(table.tableName(), table);
        }
        return map;
    }
}

package com.msp.sql.bulkupdate;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class SqlBulkUpdateCaseBuilderTest {

    @Test
    void buildsSingleColumnBulkUpdateWithOrderedParameters() {
        Map<Long, String> updates = new LinkedHashMap<>();
        updates.put(10L, "PAID");
        updates.put(20L, "SHIPPED");
        updates.put(30L, "CANCELLED");

        BulkUpdateQuery query = SqlBulkUpdateCaseBuilder.buildSingleColumn("orders", "id", "status", updates);

        assertEquals(
                "UPDATE orders SET status = CASE id WHEN ? THEN ? WHEN ? THEN ? WHEN ? THEN ? END WHERE id IN (?, ?, ?)",
                query.sql());
        assertEquals(List.of(10L, "PAID", 20L, "SHIPPED", 30L, "CANCELLED", 10L, 20L, 30L), query.parameters());
        assertEquals(3, query.rowCount());
        assertEquals(9, query.parameterCount());
        assertEquals(List.of("status"), query.updatedColumns());
    }

    @Test
    void buildsMultiColumnBulkUpdate() {
        BulkUpdateQuery query = SqlBulkUpdateCaseBuilder.forTable("products", "id")
                .columns("price", "stock")
                .row(1L, Map.of("price", 1500, "stock", 10))
                .row(2L, Map.of("price", 2500, "stock", 0))
                .build();

        assertEquals(
                "UPDATE products SET price = CASE id WHEN ? THEN ? WHEN ? THEN ? END, "
                        + "stock = CASE id WHEN ? THEN ? WHEN ? THEN ? END WHERE id IN (?, ?)",
                query.sql());
        assertEquals(List.of(1L, 1500, 2L, 2500, 1L, 10, 2L, 0, 1L, 2L), query.parameters());
        assertEquals(List.of("price", "stock"), query.updatedColumns());
    }

    @Test
    void appendsElseColumnForPartialMultiColumnUpdates() {
        BulkUpdateQuery query = SqlBulkUpdateCaseBuilder.forTable("products", "id")
                .columns("price", "stock")
                .row(1L, Map.of("price", 1500, "stock", 10))
                .row(2L, Map.of("price", 2500)) // stock intentionally omitted
                .build();

        assertEquals(
                "UPDATE products SET price = CASE id WHEN ? THEN ? WHEN ? THEN ? END, "
                        + "stock = CASE id WHEN ? THEN ? ELSE stock END WHERE id IN (?, ?)",
                query.sql());
        assertEquals(List.of(1L, 1500, 2L, 2500, 1L, 10, 1L, 2L), query.parameters());
    }

    @Test
    void preservesNullTargetValuesSafely() {
        Map<Long, String> updates = new LinkedHashMap<>();
        updates.put(1L, null);
        updates.put(2L, "active");

        BulkUpdateQuery query = SqlBulkUpdateCaseBuilder.buildSingleColumn("users", "id", "memo", updates);

        assertEquals(Arrays.asList(1L, null, 2L, "active", 1L, 2L), query.parameters());
        assertNull(query.parameters().get(1));
    }

    @Test
    void rejectsDuplicateIdsAndNullIds() {
        SqlBulkUpdateCaseBuilder builder = SqlBulkUpdateCaseBuilder.forTable("orders", "id")
                .row(1L, Map.of("status", "NEW"));

        assertThrows(IllegalArgumentException.class, () -> builder.row(1L, Map.of("status", "PAID")));
        assertThrows(IllegalArgumentException.class, () -> builder.row(null, Map.of("status", "PAID")));
    }

    @Test
    void rejectsSqlInjectionInIdentifiersAndEmptyBuilds() {
        assertThrows(IllegalArgumentException.class,
                () -> SqlBulkUpdateCaseBuilder.forTable("orders; DROP TABLE users", "id"));
        assertThrows(IllegalArgumentException.class,
                () -> SqlBulkUpdateCaseBuilder.forTable("orders", "id OR 1=1"));
        assertThrows(IllegalArgumentException.class,
                () -> SqlBulkUpdateCaseBuilder.forTable("orders", "id").columns("status; --"));
        assertThrows(IllegalStateException.class,
                () -> SqlBulkUpdateCaseBuilder.forTable("orders", "id").columns("status").build());
    }
}

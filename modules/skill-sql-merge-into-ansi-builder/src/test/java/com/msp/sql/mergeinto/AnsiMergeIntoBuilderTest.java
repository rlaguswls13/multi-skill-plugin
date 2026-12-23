package com.msp.sql.mergeinto;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class AnsiMergeIntoBuilderTest {

    @Test
    void buildsFullUpsertAnsiMergeStatement() {
        String sql = new AnsiMergeIntoBuilder("inventory", "t")
                .usingTable("inventory_stage", "s")
                .onKey("sku")
                .whenMatchedUpdate("qty", "qty")
                .whenNotMatchedInsert("sku", "sku")
                .whenNotMatchedInsert("qty", "qty")
                .build();
        assertEquals(
                "MERGE INTO inventory t USING inventory_stage s ON (t.sku = s.sku) "
                        + "WHEN MATCHED THEN UPDATE SET qty = s.qty "
                        + "WHEN NOT MATCHED THEN INSERT (sku, qty) VALUES (s.sku, s.qty)",
                sql);
    }

    @Test
    void requiresSourceAndJoinKey() {
        assertThrows(IllegalStateException.class, () -> new AnsiMergeIntoBuilder("t1", "t").build());
    }

    @Test
    void rejectsUnsafeIdentifiers() {
        assertThrows(IllegalArgumentException.class, () -> new AnsiMergeIntoBuilder("t1; DROP TABLE x", "t"));
    }
}

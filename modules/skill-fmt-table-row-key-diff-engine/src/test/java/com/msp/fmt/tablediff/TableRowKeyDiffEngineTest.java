package com.msp.fmt.tablediff;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class TableRowKeyDiffEngineTest {

    @Test
    void detectsInsertedDeletedAndColumnUpdatedRows() {
        var before = List.of(
                Map.of("id", "1", "name", "Alice", "tier", "FREE"),
                Map.of("id", "2", "name", "Bob", "tier", "PRO")
        );
        var after = List.of(
                Map.of("id", "1", "name", "Alice", "tier", "PRO"),
                Map.of("id", "3", "name", "Carol", "tier", "ENT")
        );
        var report = TableRowKeyDiffEngine.diff(before, after, "id");
        assertTrue(report.hasChanges());
        assertEquals(1, report.inserted().size());
        assertEquals(1, report.deleted().size());
        assertEquals(1, report.updated().size());
        assertEquals("tier", report.updated().get(0).deltas().get(0).column());
    }

    @Test
    void reportsNoChangesWhenTablesMatch() {
        var rows = List.of(Map.of("id", "1", "v", "x"));
        assertFalse(TableRowKeyDiffEngine.diff(rows, rows, "id").hasChanges());
    }

    @Test
    void rejectsMissingKeyColumn() {
        assertThrows(IllegalArgumentException.class,
                () -> TableRowKeyDiffEngine.diff(List.of(Map.of("other", "1")), List.of(), "id"));
    }
}

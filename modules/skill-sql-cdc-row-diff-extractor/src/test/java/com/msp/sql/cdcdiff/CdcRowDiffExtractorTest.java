package com.msp.sql.cdcdiff;

import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class CdcRowDiffExtractorTest {

    @Test
    void extractsUpdateChangesAndIgnoresAuditTimestamp() {
        var before = Map.of("id", 1, "status", "PENDING", "updated_at", "2026-01-01");
        var after = Map.of("id", 1, "status", "PAID", "updated_at", "2026-01-02");
        var diff = CdcRowDiffExtractor.diff(before, after, Set.of("updated_at"));

        assertEquals(CdcRowDiffExtractor.Operation.UPDATE, diff.operation());
        assertEquals(1, diff.changes().size());
        assertEquals("status", diff.changes().get(0).column());
        assertEquals("PENDING", diff.changes().get(0).before());
        assertEquals("PAID", diff.changes().get(0).after());
    }

    @Test
    void classifiesInsertAndDeleteRows() {
        var ins = CdcRowDiffExtractor.diff(null, Map.of("id", 10, "name", "A"));
        assertEquals(CdcRowDiffExtractor.Operation.INSERT, ins.operation());
        assertEquals(2, ins.changes().size());

        var del = CdcRowDiffExtractor.diff(Map.of("id", 10), null);
        assertEquals(CdcRowDiffExtractor.Operation.DELETE, del.operation());
        assertEquals(1, del.changes().size());
    }

    @Test
    void returnsNoopWhenRowsAreEqual() {
        var row = Map.of("id", 1, "v", "same");
        var diff = CdcRowDiffExtractor.diff(row, row);
        assertEquals(CdcRowDiffExtractor.Operation.NOOP, diff.operation());
        assertFalse(diff.hasChanges());
    }
}

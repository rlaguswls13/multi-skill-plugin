package com.msp.sql.rowdiff;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class SqlResultRowDiffComparatorTest {

    @Test
    void confirmsIdenticalResultSetsRegardlessOfRowOrder() {
        var r1 = List.<Map<String, Object>>of(Map.of("id", 1, "amt", 10), Map.of("id", 2, "amt", 20));
        var r2 = List.<Map<String, Object>>of(Map.of("id", 2, "amt", 20), Map.of("id", 1, "amt", 10));
        assertTrue(SqlResultRowDiffComparator.compare(r1, r2, "id").identical());
    }

    @Test
    void detectsMissingExtraAndMismatchedColumns() {
        var base = List.<Map<String, Object>>of(Map.of("id", 1, "amt", 10), Map.of("id", 2, "amt", 20));
        var cand = List.<Map<String, Object>>of(Map.of("id", 1, "amt", 99), Map.of("id", 3, "amt", 30));
        var report = SqlResultRowDiffComparator.compare(base, cand, "id");
        assertFalse(report.identical());
        assertEquals(List.of(2), report.missingKeys());
        assertEquals(List.of(3), report.extraKeys());
        assertEquals(1, report.mismatches().size());
        assertEquals("amt", report.mismatches().get(0).column());
    }

    @Test
    void handlesEmptyResultSets() {
        assertTrue(SqlResultRowDiffComparator.compare(List.of(), List.of(), "id").identical());
    }
}

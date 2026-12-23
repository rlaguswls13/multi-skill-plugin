package com.msp.fmt.mapdiff;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class StructuredMapDiffReportTest {

    @Test
    void detectsNestedAddedRemovedAndChangedKeys() {
        Map<String, Object> before = Map.of("db", Map.of("host", "db1", "port", 5432), "legacy", true);
        Map<String, Object> after = Map.of("db", Map.of("host", "db2", "port", 5432, "ssl", true));

        var report = StructuredMapDiffReport.diff(before, after);
        assertTrue(report.hasDifferences());
        assertEquals(3, report.entries().size());
        assertTrue(report.entries().stream().anyMatch(e -> e.path().equals("db.host") && e.type() == StructuredMapDiffReport.ChangeType.CHANGED));
        assertTrue(report.entries().stream().anyMatch(e -> e.path().equals("db.ssl") && e.type() == StructuredMapDiffReport.ChangeType.ADDED));
        assertTrue(report.entries().stream().anyMatch(e -> e.path().equals("legacy") && e.type() == StructuredMapDiffReport.ChangeType.REMOVED));
    }

    @Test
    void returnsEmptyReportForIdenticalMaps() {
        Map<String, Object> m = Map.of("a", Map.of("b", 1));
        assertFalse(StructuredMapDiffReport.diff(m, m).hasDifferences());
    }

    @Test
    void rejectsNullInput() {
        assertThrows(NullPointerException.class, () -> StructuredMapDiffReport.diff(null, Map.of()));
    }
}

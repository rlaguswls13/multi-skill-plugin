package com.msp.diffview;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class DataDiffVisualizerTest {

    @Test
    @DisplayName("Compare flat and nested map structures and generate diff metrics")
    void testDiffComparison() {
        Map<String, Object> before = Map.of(
                "name", "Alice",
                "age", 25,
                "role", "Developer",
                "settings", Map.of(
                        "theme", "light",
                        "notifications", true
                )
        );

        Map<String, Object> after = Map.of(
                "name", "Alice",
                "age", 26,             // MODIFIED
                "email", "alice@test.com", // ADDED
                // role REMOVED
                "settings", Map.of(
                        "theme", "dark",       // MODIFIED
                        "notifications", true  // UNCHANGED
                )
        );

        DiffReport report = DataDiffVisualizer.diff(before, after);

        assertTrue(report.hasChanges());
        assertEquals(1, report.getAdded().size());      // email
        assertEquals(1, report.getRemoved().size());    // role
        assertEquals(2, report.getModified().size());   // age, settings.theme
        assertEquals(2, report.getUnchanged().size());  // name, settings.notifications

        assertEquals("+1 -1 ~2 (unchanged: 2)", report.toSummaryString());

        String mdTable = report.toMarkdownTable();
        assertNotNull(mdTable);
        assertTrue(mdTable.contains("| Field Path | Diff Type | Before | After |"));
        assertTrue(mdTable.contains("`age`"));
        assertTrue(mdTable.contains("`email`"));
        assertTrue(mdTable.contains("`role`"));
        assertTrue(mdTable.contains("`settings.theme`"));
    }

    @Test
    @DisplayName("Identical maps report no changes and render no-differences markdown message")
    void testIdenticalMapsNoChanges() {
        Map<String, Object> state = Map.of("k1", "v1", "nested", Map.of("k2", 100));
        DiffReport report = DataDiffVisualizer.diff(state, state);

        assertFalse(report.hasChanges());
        assertTrue(report.getAdded().isEmpty());
        assertTrue(report.getRemoved().isEmpty());
        assertTrue(report.getModified().isEmpty());
        assertEquals(2, report.getUnchanged().size());
        assertEquals("+0 -0 ~0 (unchanged: 2)", report.toSummaryString());
        assertEquals("_No differences detected._", report.toMarkdownTable());
    }

    @Test
    @DisplayName("Null and empty maps are handled gracefully as empty states")
    void testNullAndEmptyMaps() {
        DiffReport bothNull = DataDiffVisualizer.diff(null, null);
        assertFalse(bothNull.hasChanges());
        assertTrue(bothNull.entries().isEmpty());

        DiffReport allAdded = DataDiffVisualizer.diff(null, Map.of("a", 1, "b", 2));
        assertTrue(allAdded.hasChanges());
        assertEquals(2, allAdded.getAdded().size());
        assertEquals("+2 -0 ~0 (unchanged: 0)", allAdded.toSummaryString());

        DiffReport allRemoved = DataDiffVisualizer.diff(Map.of("x", "old"), null);
        assertTrue(allRemoved.hasChanges());
        assertEquals(1, allRemoved.getRemoved().size());
        assertEquals("old", allRemoved.getRemoved().get(0).oldValue());
        assertNull(allRemoved.getRemoved().get(0).newValue());
    }

    @Test
    @DisplayName("Null values and scalar-to-map type changes are classified as MODIFIED")
    void testNullValuesAndTypeChange() {
        Map<String, Object> before = new HashMap<>();
        before.put("nullable", null);
        before.put("shape", Map.of("inner", 1));

        Map<String, Object> after = new HashMap<>();
        after.put("nullable", "present");
        after.put("shape", "flat-string");

        DiffReport report = DataDiffVisualizer.diff(before, after);
        assertEquals(2, report.getModified().size());
        assertTrue(report.getModified().stream().anyMatch(e -> e.path().equals("nullable") && e.oldValue() == null && "present".equals(e.newValue())));
        assertTrue(report.getModified().stream().anyMatch(e -> e.path().equals("shape") && "flat-string".equals(e.newValue())));
    }

    @Test
    @DisplayName("Markdown table escapes backticks, formats nulls as dash, and sorts entries by path")
    void testMarkdownFormattingAndSorting() {
        Map<String, Object> before = Map.of("z", "old`tick", "a", "keep");
        Map<String, Object> after = Map.of("z", "new`tick", "a", "keep", "m", "added");

        DiffReport report = DataDiffVisualizer.diff(before, after);
        List<String> paths = report.entries().stream().map(DiffEntry::path).toList();
        assertEquals(List.of("a", "m", "z"), paths);

        String md = report.toMarkdownTable();
        assertTrue(md.contains("`old'tick`"));
        assertTrue(md.contains("`new'tick`"));
        assertTrue(md.contains("`-`"));
        assertTrue(md.indexOf("`m`") < md.indexOf("`z`"));
    }

    @Test
    @DisplayName("DiffEntry and DiffReport enforce non-null invariants and immutability")
    void testRecordValidationAndImmutability() {
        assertThrows(NullPointerException.class, () -> new DiffEntry(null, DiffType.ADDED, null, "v"));
        assertThrows(NullPointerException.class, () -> new DiffEntry("k", null, null, "v"));
        assertThrows(NullPointerException.class, () -> new DiffReport(null));

        DiffReport report = DataDiffVisualizer.diff(Map.of("a", 1), Map.of("a", 2));
        assertThrows(UnsupportedOperationException.class, () -> report.entries().clear());
    }
}

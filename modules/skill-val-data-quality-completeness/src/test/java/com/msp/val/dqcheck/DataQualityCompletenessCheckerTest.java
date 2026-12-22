package com.msp.val.dqcheck;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class DataQualityCompletenessCheckerTest {

    @Test
    void detectsNullRateDuplicateKeyAndOutOfRangeValues() {
        Map<String, Object> r1 = new HashMap<>(); r1.put("id", 1); r1.put("age", 25);
        Map<String, Object> r2 = new HashMap<>(); r2.put("id", 1); r2.put("age", 200);
        Map<String, Object> r3 = new HashMap<>(); r3.put("id", 2); r3.put("age", null);

        var reports = DataQualityCompletenessChecker.evaluate(List.of(r1, r2, r3), List.of(
                new DataQualityCompletenessChecker.ColumnRule("id", 1.0, true, null, null),
                new DataQualityCompletenessChecker.ColumnRule("age", 0.9, false, 0.0, 120.0)));

        assertFalse(reports.get(0).passed());
        assertFalse(reports.get(1).passed());
        assertEquals(1, reports.get(1).outOfRangeCount());
    }

    @Test
    void passesCleanDataset() {
        var rows = List.<Map<String, Object>>of(Map.of("id", 1, "score", 80), Map.of("id", 2, "score", 95));
        var reports = DataQualityCompletenessChecker.evaluate(rows, List.of(
                new DataQualityCompletenessChecker.ColumnRule("id", 1.0, true, 1.0, 100.0),
                new DataQualityCompletenessChecker.ColumnRule("score", 1.0, false, 0.0, 100.0)));
        assertTrue(reports.stream().allMatch(DataQualityCompletenessChecker.ColumnQualityReport::passed));
    }

    @Test
    void handlesEmptyDatasetCleanly() {
        var reports = DataQualityCompletenessChecker.evaluate(List.of(),
                List.of(new DataQualityCompletenessChecker.ColumnRule("id", 1.0, true, null, null)));
        assertTrue(reports.get(0).passed());
    }
}

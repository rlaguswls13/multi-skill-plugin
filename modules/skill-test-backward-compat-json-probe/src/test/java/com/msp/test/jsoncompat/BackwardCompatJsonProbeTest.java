package com.msp.test.jsoncompat;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class BackwardCompatJsonProbeTest {

    @Test
    void allowsAdditiveFieldsAsBackwardCompatible() {
        var v1 = Map.of("id", 1, "user", Map.of("name", "Kim"));
        var v2 = Map.of("id", 1, "user", Map.of("name", "Kim", "tier", "PRO"), "extra", true);
        var report = BackwardCompatJsonProbe.check(v1, v2);
        assertTrue(report.compatible());
        assertEquals(2, report.additiveChanges().size());
    }

    @Test
    void detectsRemovedFieldAndTypeBreakage() {
        var v1 = Map.of("id", 1, "amount", 100);
        var v2 = Map.of("id", "1");
        var report = BackwardCompatJsonProbe.check(v1, v2);
        assertFalse(report.compatible());
        assertEquals(2, report.breakingChanges().size());
    }

    @Test
    void handlesIdenticalPayloads() {
        var m = Map.of("ok", true);
        var report = BackwardCompatJsonProbe.check(m, m);
        assertTrue(report.compatible());
        assertTrue(report.additiveChanges().isEmpty());
    }
}

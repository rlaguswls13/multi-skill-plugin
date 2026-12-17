package com.msp.fmt.swaggerdiff;

import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class SwaggerPathDiffCheckerTest {

    @Test
    void detectsBreakingRemovedEndpointAndNonBreakingAddition() {
        var before = Map.of("/users", Set.of("GET", "DELETE"));
        var after = Map.of("/users", Set.of("GET", "POST"));

        var report = SwaggerPathDiffChecker.diff(before, after);
        assertTrue(report.hasBreakingChanges());
        assertEquals(1, report.removed().size());
        assertEquals("DELETE /users", report.removed().get(0).key());
        assertEquals(1, report.added().size());
        assertEquals("POST /users", report.added().get(0).key());
        assertEquals(1, report.unchanged().size());
    }

    @Test
    void reportsNoBreakingChangesOnAdditiveEvolution() {
        var before = Map.of("/health", Set.of("GET"));
        var after = Map.of("/health", Set.of("GET"), "/metrics", Set.of("GET"));
        var report = SwaggerPathDiffChecker.diff(before, after);
        assertFalse(report.hasBreakingChanges());
        assertEquals(1, report.added().size());
    }

    @Test
    void handlesEmptyMaps() {
        var report = SwaggerPathDiffChecker.diff(Map.of(), Map.of());
        assertFalse(report.hasBreakingChanges());
        assertTrue(report.added().isEmpty());
    }
}

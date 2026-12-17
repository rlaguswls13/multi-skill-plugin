package com.msp.time.maintwindow;

import org.junit.jupiter.api.Test;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class MaintenanceWindowPlannerTest {

    @Test
    void detectsActiveMaintenanceWindow() {
        var spec = new MaintenanceWindowPlanner.WindowSpec(
                Set.of(DayOfWeek.SUNDAY), LocalTime.of(2, 0), Duration.ofHours(2), ZoneOffset.UTC);
        var planner = new MaintenanceWindowPlanner(spec, Set.of());

        // 2026-01-04 is Sunday
        assertTrue(planner.isInMaintenance(Instant.parse("2026-01-04T02:30:00Z")));
        assertFalse(planner.isInMaintenance(Instant.parse("2026-01-04T04:00:00Z")));
    }

    @Test
    void skipsBlackoutDateWhenFindingNextWindow() {
        var spec = new MaintenanceWindowPlanner.WindowSpec(
                Set.of(DayOfWeek.SUNDAY), LocalTime.of(2, 0), Duration.ofHours(1), ZoneOffset.UTC);
        var planner = new MaintenanceWindowPlanner(spec, Set.of(LocalDate.of(2026, 1, 4)));

        var next = planner.nextWindowAfter(Instant.parse("2026-01-01T00:00:00Z"), 30).orElseThrow();
        assertEquals(Instant.parse("2026-01-11T02:00:00Z"), next.start());
    }

    @Test
    void listsUpcomingWindows() {
        var spec = new MaintenanceWindowPlanner.WindowSpec(
                Set.of(DayOfWeek.MONDAY), LocalTime.of(0, 0), Duration.ofHours(1), ZoneOffset.UTC);
        var planner = new MaintenanceWindowPlanner(spec, Set.of());
        assertEquals(2, planner.upcomingWindows(Instant.parse("2026-01-01T00:00:00Z"), 2, 30).size());
    }
}

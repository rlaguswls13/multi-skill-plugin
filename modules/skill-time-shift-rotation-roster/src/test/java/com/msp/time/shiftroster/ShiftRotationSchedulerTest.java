package com.msp.time.shiftroster;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class ShiftRotationSchedulerTest {

    @Test
    void fourTeamDayNightOffRestRotationHasZeroHoursGapOverFullCycle() {
        List<ShiftType> pattern = List.of(
                ShiftType.day(12.0),
                ShiftType.night(12.0),
                ShiftType.off(),
                ShiftType.rest()
        );
        List<String> teams = List.of("Team-A", "Team-B", "Team-C", "Team-D");

        // 8 days = 2 full 4-day cycles
        RosterPlan plan = ShiftRotationScheduler.generateShiftRoster(
                LocalDate.of(2026, 6, 1),
                LocalDate.of(2026, 6, 8),
                teams,
                pattern,
                1,
                List.of()
        );

        assertEquals(32, plan.assignments().size());
        assertEquals(0.0, plan.maxHoursGap(), 1e-9);
        for (String team : teams) {
            MemberFairnessStats stats = plan.fairnessSummary().get(team);
            assertEquals(4, stats.workingShifts());
            assertEquals(4, stats.offShifts());
            assertEquals(48.0, stats.totalHours(), 1e-9);
            assertEquals(2, stats.nightOrOnCallShifts());
        }

        // On day 1, each shift code is covered by exactly one team
        List<String> day1Codes = plan.assignmentsForDate(LocalDate.of(2026, 6, 1))
                .stream().map(a -> a.shift().code()).toList();
        assertEquals(List.of("D", "N", "B", "O"), day1Codes);
    }

    @Test
    void appliesPtoOverrideAndReflectsInFairnessStats() {
        List<ShiftType> pattern = List.of(ShiftType.day(8.0), ShiftType.night(8.0), ShiftType.off());
        ShiftOverride pto = ShiftOverride.pto(LocalDate.of(2026, 6, 1), "alice", "Annual leave");

        RosterPlan plan = ShiftRotationScheduler.generateShiftRoster(
                LocalDate.of(2026, 6, 1),
                LocalDate.of(2026, 6, 3),
                List.of("alice", "bob"),
                pattern,
                1,
                List.of(pto)
        );

        ShiftAssignment aliceDay1 = plan.assignmentsForMember("alice").get(0);
        assertTrue(aliceDay1.overridden());
        assertEquals("PTO", aliceDay1.shift().code());
        assertEquals(8.0, plan.fairnessSummary().get("alice").totalHours(), 1e-9);
        assertEquals(16.0, plan.fairnessSummary().get("bob").totalHours(), 1e-9);
        assertEquals(8.0, plan.maxHoursGap(), 1e-9);
    }

    @Test
    void onCallRotationPicksFairFallbackWhenPrimaryOnPto() {
        List<String> engineers = List.of("eng-1", "eng-2", "eng-3");
        // Daily rotation for 6 days (Jun 1..6), eng-1 on PTO on Jun 1
        Map<String, Set<LocalDate>> pto = Map.of("eng-1", Set.of(LocalDate.of(2026, 6, 1)));

        RosterPlan plan = ShiftRotationScheduler.generateOnCallRotation(
                LocalDate.of(2026, 6, 1),
                LocalDate.of(2026, 6, 6),
                engineers,
                1,
                pto,
                ShiftType.onCall(24.0)
        );

        assertEquals(6, plan.assignments().size());
        ShiftAssignment day1 = plan.assignments().get(0);
        assertTrue(day1.overridden());
        assertEquals("eng-2", day1.memberId());
        assertTrue(day1.note().contains("eng-1"));

        // Verify nobody on PTO was scheduled
        assertNotEquals("eng-1", day1.memberId());
        assertEquals(1, plan.fairnessSummary().get("eng-1").workingShifts());
        assertEquals(3, plan.fairnessSummary().get("eng-2").workingShifts());
        assertEquals(2, plan.fairnessSummary().get("eng-3").workingShifts());
    }

    @Test
    void weeklyOnCallRotationAssignsSevenConsecutiveDaysPerEngineer() {
        RosterPlan plan = ShiftRotationScheduler.generateOnCallRotation(
                LocalDate.of(2026, 6, 1),
                LocalDate.of(2026, 6, 14),
                List.of("alice", "bob"),
                7,
                Map.of(),
                ShiftType.onCall(24.0)
        );
        assertEquals(14, plan.assignments().size());
        assertEquals(7, plan.assignmentsForMember("alice").size());
        assertEquals(7, plan.assignmentsForMember("bob").size());
        assertEquals(0.0, plan.maxHoursGap(), 1e-9);
    }

    @Test
    void rejectsAllMembersOnPtoAndInvalidInputs() {
        Map<String, Set<LocalDate>> allPto = Map.of(
                "a", Set.of(LocalDate.of(2026, 6, 1)),
                "b", Set.of(LocalDate.of(2026, 6, 1))
        );
        assertThrows(IllegalStateException.class, () -> ShiftRotationScheduler.generateOnCallRotation(
                LocalDate.of(2026, 6, 1), LocalDate.of(2026, 6, 1),
                List.of("a", "b"), 1, allPto, ShiftType.onCall(24.0)));

        assertThrows(IllegalArgumentException.class, () -> ShiftRotationScheduler.generateShiftRoster(
                LocalDate.of(2026, 6, 5), LocalDate.of(2026, 6, 1),
                List.of("a"), List.of(ShiftType.day(8.0)), 1, List.of()));

        assertThrows(IllegalArgumentException.class, () -> ShiftRotationScheduler.generateShiftRoster(
                LocalDate.of(2026, 6, 1), LocalDate.of(2026, 6, 2),
                List.of("a", "a"), List.of(ShiftType.day(8.0)), 1, List.of()));
    }
}
